package pedro.cost.control.security;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import pedro.cost.control.domain.user.entities.User;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET_A = Base64.getEncoder().encodeToString("a".repeat(48).getBytes());
    private static final String SECRET_B = Base64.getEncoder().encodeToString("b".repeat(48).getBytes());

    private final CustomUserDetails user = new CustomUserDetails(User.builder().id(1L).email("pessoa@test.com").build());

    @Test
    void tokenShouldWorkOnlyInTheProfileThatIssuedIt() {
        JwtService prod = service(SECRET_A, "cost-control-prod");
        String token = prod.generateToken(user);

        assertThat(prod.isTokenValid(token, user)).isTrue();
        assertThatThrownBy(() -> service(SECRET_B, "cost-control-dev").extractUsername(token)).isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> service(SECRET_A, "cost-control-dev").extractUsername(token)).isInstanceOf(JwtException.class);
    }

    private static JwtService service(String secret, String issuer) {
        JwtService service = new JwtService();
        ReflectionTestUtils.setField(service, "secretKey", secret);
        ReflectionTestUtils.setField(service, "issuer", issuer);
        return service;
    }
}
