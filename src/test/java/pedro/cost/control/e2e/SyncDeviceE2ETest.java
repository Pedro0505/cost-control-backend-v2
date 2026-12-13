package pedro.cost.control.e2e;

import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import pedro.cost.control.builders.dto.TestUser;
import pedro.cost.control.domain.sync.repositories.SyncDeviceRepository;
import pedro.cost.control.domain.sync.services.SyncInboxService;
import pedro.cost.control.helpers.BaseE2ETest;

import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SyncDeviceE2ETest extends BaseE2ETest {

    private static final String DEVICES = "/api/v2/sync/devices";
    private static final String INBOX = "/api/v2/sync/inbox";

    @Autowired private SyncDeviceRepository syncDeviceRepository;
    @Autowired private SyncInboxService syncInboxService;

    private TestUser user;
    private TestUser otherUser;

    @BeforeAll
    void createUsers() {
        user = authHelper.createUser("syncDeviceUser", "syncdeviceuser@test.com");
        otherUser = authHelper.createUser("syncDeviceOther", "syncdeviceother@test.com");
    }

    @BeforeEach
    @AfterEach
    void clean() {
        syncDeviceRepository.deleteAll();
        syncInboxService.clear(user.user().getId());
        syncInboxService.clear(otherUser.user().getId());
    }

    private String pair(TestUser owner, String name) {
        return authenticatedRequest(owner).contentType("application/json")
                .body(Map.of("name", name))
                .when().post(DEVICES)
                .then().statusCode(201)
                .body("device.name", equalTo(name))
                .body("token", startsWith("ccd_"))
                .extract().path("token");
    }

    private RequestSpecification device(String token) {
        return given().header("Authorization", "Bearer " + token);
    }

    private Map<String, Object> emptyPackage() {
        return Map.of(
                "format", "cost-control-sync",
                "version", 2,
                "source", "app",
                "exportedAt", "2026-12-11T10:00:00Z",
                "contracts", List.of(),
                "people", List.of(),
                "months", List.of()
        );
    }

    @Test
    void pairedDeviceShouldPingExportAndSendToInbox() {
        String token = pair(user, "Celular do Pedro");

        device(token).when().get("/api/v2/sync/ping")
                .then().statusCode(200)
                .body("username", equalTo("syncDeviceUser"))
                .body("deviceName", equalTo("Celular do Pedro"));

        device(token).when().get("/api/v2/sync/export")
                .then().statusCode(200)
                .body("format", equalTo("cost-control-sync"));

        authenticatedRequest(user).when().get(INBOX).then().statusCode(204);

        device(token).contentType("application/json").body(emptyPackage())
                .when().post(INBOX)
                .then().statusCode(200)
                .body("deviceName", equalTo("Celular do Pedro"))
                .body("data", nullValue());

        authenticatedRequest(user).when().get(INBOX)
                .then().statusCode(200)
                .body("deviceName", equalTo("Celular do Pedro"))
                .body("receivedAt", notNullValue())
                .body("data.source", equalTo("app"));

        authenticatedRequest(otherUser).when().get(INBOX).then().statusCode(204);

        authenticatedRequest(user).when().delete(INBOX).then().statusCode(204);
        authenticatedRequest(user).when().get(INBOX).then().statusCode(204);

        authenticatedRequest(user).when().get(DEVICES)
                .then().statusCode(200)
                .body("size()", equalTo(1))
                .body("[0].lastSeenAt", notNullValue());
    }

    @Test
    void deviceTokenShouldOnlyReachSyncEndpoints() {
        String token = pair(user, "Celular");

        device(token).when().get(DEVICES).then().statusCode(403);
        device(token).when().get("/api/v2/sync/network").then().statusCode(403);
        device(token).when().get("/api/v2/sync/merge").then().statusCode(204);
        device(token).when().delete("/api/v2/sync/merge").then().statusCode(204);
        device(token).contentType("application/json").body(Map.of()).when().post("/api/v2/sync/merge").then().statusCode(403);
        device(token).contentType("application/json").body(Map.of("data", emptyPackage(), "months", List.of(), "updateContracts", false))
                .when().post("/api/v2/sync/import").then().statusCode(403);
    }

    @Test
    void revokedOrUnknownTokenShouldBeRejected() {
        String token = pair(user, "Celular");
        Long id = authenticatedRequest(user).when().get(DEVICES).then().extract().jsonPath().getLong("[0].id");

        authenticatedRequest(otherUser).when().delete(DEVICES + "/" + id).then().statusCode(404);
        authenticatedRequest(user).when().delete(DEVICES + "/" + id).then().statusCode(204);

        device(token).when().get("/api/v2/sync/ping").then().statusCode(401);
        device("ccd_inexistente").when().get("/api/v2/sync/ping").then().statusCode(401);
        assertThat(syncDeviceRepository.count()).isZero();
    }

    @Test
    void inboxShouldRejectForeignContent() {
        String token = pair(user, "Celular");
        Map<String, Object> wrong = new java.util.HashMap<>(emptyPackage());
        wrong.put("format", "outro");

        device(token).contentType("application/json").body(wrong)
                .when().post(INBOX).then().statusCode(400);
    }

    @Test
    void networkShouldDescribeHowToReachTheServer() {
        authenticatedRequest(user).when().get("/api/v2/sync/network")
                .then().statusCode(200)
                .body("apiPath", equalTo("/api/v2"))
                .body("port", notNullValue())
                .body("addresses", notNullValue());
    }
}
