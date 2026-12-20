package pedro.cost.control.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.util.Date;
import java.util.Objects;
import java.util.function.Function;

@Service
public class JwtService {

    public static final Duration TOKEN_TTL = Duration.ofHours(24);

    private static final String VERSION_CLAIM = "ver";

    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${jwt.issuer}")
    private String issuer;

    public String generateToken(CustomUserDetails userDetails) {
        return Jwts.builder()
                .issuer(issuer)
                .subject(String.valueOf(userDetails.getId()))
                .claim("email", userDetails.getUsername())
                .claim(VERSION_CLAIM, userDetails.getUser().getTokenVersion())
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + TOKEN_TTL.toMillis()))
                .signWith(getSignInKey())
                .compact();
    }

    public Long extractUserId(String token) {
        String subject = extractClaim(token, Claims::getSubject);

        return Long.valueOf(subject);
    }

    public String extractUsername(String token) {
        Claims claims = extractAllClaims(token);

        return claims.get("email").toString();
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        final Long userId = extractUserId(token);

        final CustomUserDetails authenticated = (CustomUserDetails) userDetails;

        final Integer version = extractClaim(token, claims -> claims.get(VERSION_CLAIM, Integer.class));

        return userId.equals(authenticated.getId())
                && Objects.equals(version, authenticated.getUser().getTokenVersion())
                && !isTokenExpired(token);
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    private <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        Claims claims = extractAllClaims(token);

        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSignInKey())
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private SecretKey getSignInKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);

        return Keys.hmacShaKeyFor(keyBytes);
    }
}
