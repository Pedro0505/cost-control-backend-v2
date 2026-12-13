package pedro.cost.control.security;

import org.junit.jupiter.api.Test;
import pedro.cost.control.config.exceptions.TooManyRequestsException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginAttemptServiceTest {

    private static final String EMAIL = "pessoa@test.com";
    private static final String ADDRESS = "192.168.0.10";

    private final AdjustableClock clock = new AdjustableClock();
    private final LoginAttemptService service = new LoginAttemptService(clock);

    @Test
    void shouldBlockOnlyTheAddressThatFailedAndReleaseAfterTheWindow() {
        fail(EMAIL, LoginAttemptService.MAX_FAILURES_PER_ACCOUNT);

        assertThatThrownBy(() -> service.ensureAllowed(" PESSOA@test.com", ADDRESS)).isInstanceOf(TooManyRequestsException.class);
        assertThatCode(() -> service.ensureAllowed(EMAIL, "127.0.0.1")).doesNotThrowAnyException();

        clock.now = clock.now.plus(LoginAttemptService.WINDOW);
        assertThatCode(() -> service.ensureAllowed(EMAIL, ADDRESS)).doesNotThrowAnyException();
    }

    @Test
    void successShouldResetTheAccountCounter() {
        fail(EMAIL, LoginAttemptService.MAX_FAILURES_PER_ACCOUNT - 1);
        service.recordSuccess(EMAIL, ADDRESS);
        fail(EMAIL, 1);

        assertThatCode(() -> service.ensureAllowed(EMAIL, ADDRESS)).doesNotThrowAnyException();
    }

    @Test
    void shouldBlockAnAddressThatTriesManyAccounts() {
        for (int i = 0; i < LoginAttemptService.MAX_FAILURES_PER_ADDRESS; i++) {
            fail("conta" + i + "@test.com", 1);
        }

        assertThatThrownBy(() -> service.ensureAllowed("outra@test.com", ADDRESS)).isInstanceOf(TooManyRequestsException.class);
    }

    private void fail(String email, int times) {
        for (int i = 0; i < times; i++) {
            service.recordFailure(email, ADDRESS);
        }
    }

    private static final class AdjustableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
