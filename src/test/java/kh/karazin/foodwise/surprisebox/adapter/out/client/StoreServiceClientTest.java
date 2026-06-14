package kh.karazin.foodwise.surprisebox.adapter.out.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class StoreServiceClientTest {

    private static final String BASE_URL = "http://store-service:8083";

    private MockRestServiceServer mockServer;
    private StoreServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        mockServer = MockRestServiceServer.bindTo(builder).build();
        client = new StoreServiceClient(builder.build());
    }

    @Test
    void fetchStoreInfo_returnsName_andUnpacksNestedLocation() {
        UUID storeId = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
        // ADR 0010: internal endpoints return the DTO directly, no envelope.
        String body = """
                {
                  "id": "%s",
                  "name": "Green Cafe",
                  "location": { "latitude": 50.45, "longitude": 30.52 }
                }
                """.formatted(storeId);

        mockServer.expect(requestTo(BASE_URL + "/internal/stores/" + storeId))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        StoreServiceClient.StoreInfo info = client.fetchStoreInfo(storeId);

        assertNotNull(info);
        assertEquals("Green Cafe", info.name());
        assertEquals(50.45, info.latitude());
        assertEquals(30.52, info.longitude());
        mockServer.verify();
    }

    @Test
    void fetchStoreInfo_returnsNull_whenBodyIsLiteralNull() {
        // Defensive: contract guarantees a DTO on 200 OK; literal-null body
        // falls through the null-check path.
        UUID storeId = UUID.fromString("11111111-2222-3333-4444-555555555555");

        mockServer.expect(requestTo(BASE_URL + "/internal/stores/" + storeId))
                .andRespond(withSuccess("null", MediaType.APPLICATION_JSON));

        assertNull(client.fetchStoreInfo(storeId));
        mockServer.verify();
    }
}
