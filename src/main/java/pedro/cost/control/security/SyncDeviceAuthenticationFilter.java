package pedro.cost.control.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import pedro.cost.control.config.errorHandler.ErrorResponse;
import pedro.cost.control.domain.sync.entities.SyncDevice;
import pedro.cost.control.domain.sync.services.SyncDeviceService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class SyncDeviceAuthenticationFilter extends OncePerRequestFilter {

    private static final Set<String> ALLOWED = Set.of(
            "GET /api/v2/sync/export",
            "GET /api/v2/sync/ping",
            "POST /api/v2/sync/inbox",
            "GET /api/v2/sync/merge",
            "DELETE /api/v2/sync/merge"
    );

    private final SyncDeviceService syncDeviceService;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ") || !SyncDeviceService.isDeviceToken(authHeader.substring(7))) {
            filterChain.doFilter(request, response);

            return;
        }

        Optional<SyncDevice> device = syncDeviceService.authenticate(authHeader.substring(7));

        if (device.isEmpty()) {
            reject(response, HttpStatus.UNAUTHORIZED, "Este celular não está mais pareado. Pareie de novo pela tela Sincronizar do computador.");

            return;
        }

        if (!ALLOWED.contains(request.getMethod() + " " + request.getRequestURI())) {
            reject(response, HttpStatus.FORBIDDEN, "O celular pareado só pode usar a sincronização");

            return;
        }

        CustomUserDetails userDetails = new CustomUserDetails(device.get().getUser());
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                userDetails, null, userDetails.getAuthorities()
        );
        authentication.setDetails(new SyncDeviceDetails(device.get().getId(), device.get().getName()));
        SecurityContextHolder.getContext().setAuthentication(authentication);

        filterChain.doFilter(request, response);
    }

    private void reject(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), new ErrorResponse(message, status.value()));
    }
}
