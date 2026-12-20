package pedro.cost.control.e2e;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class AccessE2ETest {

    private static final String AUTH = "/api/v2/auth";
    private static final String PASSWORD = "segredo1";

    @Autowired private MockMvc mockMvc;

    private String email;

    @BeforeEach
    void register() throws Exception {
        email = UUID.randomUUID() + "@test.com";
        mockMvc.perform(registration(email)).andExpect(status().isCreated());
    }

    @Test
    void missingOrInvalidTokenShouldAnswerUnauthorized() throws Exception {
        mockMvc.perform(get(AUTH + "/me")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message", containsString("sessão expirou")));
        mockMvc.perform(get(AUTH + "/me").header("Authorization", "Bearer invalido")).andExpect(status().isUnauthorized());
    }

    @Test
    void registrationShouldBeRefusedFromOtherDevices() throws Exception {
        mockMvc.perform(registration(UUID.randomUUID() + "@test.com").with(from("192.168.0.50")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("próprio computador")));
    }

    @Test
    void repeatedWrongPasswordsShouldBlockTheLogin() throws Exception {
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(login("errada").with(from("192.168.0.51"))).andExpect(status().isUnauthorized());
        }

        mockMvc.perform(login(PASSWORD).with(from("192.168.0.51"))).andExpect(status().isTooManyRequests());
        mockMvc.perform(login(PASSWORD)).andExpect(status().isNoContent());
    }

    @Test
    void onlyLocalOriginsShouldBeAllowed() throws Exception {
        mockMvc.perform(login(PASSWORD).header("Origin", "http://site-estranho.com")).andExpect(status().isForbidden());
        mockMvc.perform(login(PASSWORD).header("Origin", "http://localhost:3000"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    void passwordShouldChangeOnlyWithTheCurrentOne() throws Exception {
        String token = mockMvc.perform(login(PASSWORD)).andReturn().getResponse().getCookie("auth_token").getValue();

        mockMvc.perform(password(token, "errada", "novasenha")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("currentPassword")));
        mockMvc.perform(password(token, PASSWORD, "123")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("newPassword")));
        mockMvc.perform(password(token, PASSWORD, "novasenha")).andExpect(status().isNoContent()).andExpect(cookie().httpOnly("auth_token", true));
        mockMvc.perform(get(AUTH + "/me").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
        mockMvc.perform(login(PASSWORD)).andExpect(status().isUnauthorized());
        mockMvc.perform(login("novasenha")).andExpect(status().isNoContent());
    }

    @Test
    void sessionCookieShouldAuthenticateUntilLogout() throws Exception {
        Cookie session = mockMvc.perform(login(PASSWORD))
                .andExpect(cookie().httpOnly("auth_token", true))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
                .andReturn().getResponse().getCookie("auth_token");

        mockMvc.perform(get(AUTH + "/me").cookie(session)).andExpect(status().isOk());
        mockMvc.perform(post(AUTH + "/logout").cookie(session))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("auth_token", 0));
        mockMvc.perform(get(AUTH + "/me").cookie(session)).andExpect(status().isUnauthorized());
        mockMvc.perform(post(AUTH + "/logout")).andExpect(status().isNoContent());
    }

    @Test
    void malformedBodyShouldAnswerWithAReadableMessage() throws Exception {
        mockMvc.perform(post(AUTH + "/login").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("formato inválido")));
    }

    private MockHttpServletRequestBuilder registration(String newEmail) {
        return post(AUTH + "/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"username\":\"%s\",\"password\":\"%s\"}".formatted(newEmail, newEmail, PASSWORD));
    }

    private MockHttpServletRequestBuilder login(String password) {
        return post(AUTH + "/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
    }

    private MockHttpServletRequestBuilder password(String token, String current, String next) {
        return put(AUTH + "/password").header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, next));
    }

    private static RequestPostProcessor from(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }
}
