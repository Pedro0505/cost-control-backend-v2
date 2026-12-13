package pedro.cost.control.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import pedro.cost.control.config.exceptions.TooManyRequestsException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginAttemptService {

    static final int MAX_FAILURES_PER_ACCOUNT = 5;
    static final int MAX_FAILURES_PER_ADDRESS = 30;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private record Attempts(int failures, Instant expiresAt) {}

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    public LoginAttemptService() {
        this(Clock.systemUTC());
    }

    LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    public void ensureAllowed(String email, String address) {
        if (failuresOf(accountKey(email, address)) >= MAX_FAILURES_PER_ACCOUNT || failuresOf(address) >= MAX_FAILURES_PER_ADDRESS) {
            throw new TooManyRequestsException("Muitas tentativas de login. Aguarde " + WINDOW.toMinutes() + " minutos e tente de novo");
        }
    }

    public void recordFailure(String email, String address) {
        Instant now = clock.instant();
        attempts.values().removeIf(entry -> !entry.expiresAt().isAfter(now));
        increment(accountKey(email, address), now);
        increment(address, now);
    }

    public void recordSuccess(String email, String address) {
        attempts.remove(accountKey(email, address));
    }

    private void increment(String key, Instant now) {
        attempts.merge(key, new Attempts(1, now.plus(WINDOW)), (current, first) -> new Attempts(current.failures() + 1, first.expiresAt()));
    }

    private int failuresOf(String key) {
        Attempts entry = attempts.get(key);

        return entry == null || !entry.expiresAt().isAfter(clock.instant()) ? 0 : entry.failures();
    }

    private static String accountKey(String email, String address) {
        return address + "|" + email.trim().toLowerCase(Locale.ROOT);
    }
}
