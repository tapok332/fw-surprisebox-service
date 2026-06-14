package kh.karazin.foodwise.surprisebox.adapter.in.rest;

import kh.karazin.foodwise.common.exception.FoodWiseErrorCode;
import kh.karazin.foodwise.common.exception.FoodWiseException;
import kh.karazin.foodwise.common.exception.GlobalExceptionHandler;
import kh.karazin.foodwise.common.money.Money;
import kh.karazin.foodwise.common.money.MoneyJacksonModule;
import kh.karazin.foodwise.surprisebox.application.port.in.SurpriseBoxUseCase;
import kh.karazin.foodwise.surprisebox.domain.StoreId;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBox;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBoxId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

import java.util.Currency;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Slice test for {@link InternalSurpriseBoxController}.
 *
 * <p>Standalone {@code MockMvc} per project convention. Locks ADR 0010 contract:
 * {@code InternalSurpriseBoxDto} only (no envelope, no public fields),
 * {@code decrement-stock} returns 204 No Content. The controller maps the domain
 * aggregate returned by the use case to the internal wire DTO.
 */
class InternalSurpriseBoxControllerTest {

    private static final Currency UAH = Currency.getInstance("UAH");

    private SurpriseBoxUseCase surpriseBoxUseCase;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        surpriseBoxUseCase = mock(SurpriseBoxUseCase.class);
        JsonMapper jsonMapper = JsonMapper.builder()
                .addModule(new MoneyJacksonModule())
                .build();
        mockMvc = MockMvcBuilders
                .standaloneSetup(new InternalSurpriseBoxController(surpriseBoxUseCase))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new JacksonJsonHttpMessageConverter(jsonMapper))
                .build();
    }

    @Test
    void getSurpriseBox_returns_typed_InternalSurpriseBoxDto_without_pickup_or_rating() throws Exception {
        UUID boxId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        UUID storeId = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
        SurpriseBox box = SurpriseBox.restore(
                new SurpriseBoxId(boxId), new StoreId(storeId), "Sweet Bakery",
                50.0044, 36.2350, "Pastry Surprise", "rich description",
                Money.ofMinor(599, UAH), Money.ofMinor(999, UAH),
                "https://cdn.example.com/box.png",
                null, null, 5, false, 4.5, true, "bakery");
        when(surpriseBoxUseCase.getById(eq(new SurpriseBoxId(boxId)))).thenReturn(box);

        mockMvc.perform(get("/internal/surprise-boxes/{boxId}", boxId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(boxId.toString()))
                .andExpect(jsonPath("$.title").value("Pastry Surprise"))
                .andExpect(jsonPath("$.price.amount").value("5.99"))
                .andExpect(jsonPath("$.price.currency").value("UAH"))
                .andExpect(jsonPath("$.stock").value(5))
                .andExpect(jsonPath("$.store.storeId").value(storeId.toString()))
                .andExpect(jsonPath("$.store.name").value("Sweet Bakery"))
                .andExpect(jsonPath("$.location.latitude").value(50.0044))
                .andExpect(jsonPath("$.location.longitude").value(36.2350))
                // forbidden public-DTO fields MUST NOT leak
                .andExpect(jsonPath("$.description").doesNotExist())
                .andExpect(jsonPath("$.retailPrice").doesNotExist())
                .andExpect(jsonPath("$.currency").doesNotExist())
                .andExpect(jsonPath("$.discountPercentage").doesNotExist())
                .andExpect(jsonPath("$.pickup").doesNotExist())
                .andExpect(jsonPath("$.deliveryAvailable").doesNotExist())
                .andExpect(jsonPath("$.rating").doesNotExist())
                .andExpect(jsonPath("$.recommended").doesNotExist())
                .andExpect(jsonPath("$.category").doesNotExist())
                // no envelope per ADR 0010
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.success").doesNotExist())
                .andExpect(jsonPath("$.error").doesNotExist());
    }

    @Test
    void getSurpriseBox_returns_404_when_box_missing() throws Exception {
        UUID boxId = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
        when(surpriseBoxUseCase.getById(eq(new SurpriseBoxId(boxId))))
                .thenThrow(FoodWiseException.errorWithDescription(
                        FoodWiseErrorCode.ENTITY_NOT_FOUND, "Surprise box not found: " + boxId));

        mockMvc.perform(get("/internal/surprise-boxes/{boxId}", boxId))
                .andExpect(status().isNotFound());
    }

    @Test
    void decrementStock_returns_204_no_content_no_body() throws Exception {
        UUID boxId = UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");

        mockMvc.perform(post("/internal/surprise-boxes/{boxId}/decrement-stock", boxId))
                .andExpect(status().isNoContent());

        verify(surpriseBoxUseCase).decrementStock(new SurpriseBoxId(boxId));
    }

    @Test
    void decrementStock_returns_409_when_no_stock_available() throws Exception {
        UUID boxId = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");
        org.mockito.Mockito.doThrow(FoodWiseException.errorWithDescription(
                        FoodWiseErrorCode.RESOURCE_UNAVAILABLE, "No stock available"))
                .when(surpriseBoxUseCase).decrementStock(new SurpriseBoxId(boxId));

        mockMvc.perform(post("/internal/surprise-boxes/{boxId}/decrement-stock", boxId))
                .andExpect(status().isConflict());
    }
}
