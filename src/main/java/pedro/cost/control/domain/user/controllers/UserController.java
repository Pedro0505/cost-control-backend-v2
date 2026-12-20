package pedro.cost.control.domain.user.controllers;

import pedro.cost.control.domain.user.dtos.ChangePasswordRequest;
import org.springframework.web.bind.annotation.PutMapping;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import pedro.cost.control.domain.user.dtos.UserLoginRequest;
import pedro.cost.control.domain.user.dtos.UserMeResponse;
import pedro.cost.control.domain.user.dtos.UserRegisterRequest;
import pedro.cost.control.domain.user.services.UserService;
import pedro.cost.control.security.AuthCookies;
import pedro.cost.control.security.CustomUserDetails;
import org.springframework.http.HttpHeaders;

@RestController
@RequestMapping("/api/v2/auth")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    private final AuthCookies authCookies;

    @Operation(security = {})
    @PostMapping("/register")
    public ResponseEntity<Void> register(@Valid @RequestBody UserRegisterRequest request, HttpServletRequest http) {
        userService.register(request, http.getRemoteAddr());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .build();
    }

    @Operation(security = {})
    @PostMapping("/login")
    public ResponseEntity<Void> login(@Valid @RequestBody UserLoginRequest request, HttpServletRequest http) {
        String token = userService.login(request, http.getRemoteAddr());

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, authCookies.issue(token).toString())
                .build();
    }

    @Operation(security = {})
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails != null) {
            userService.logout(userDetails.getId());
        }

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, authCookies.clear().toString())
                .build();
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String token = userService.changePassword(request, userDetails.getId());

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, authCookies.issue(token).toString())
                .build();
    }

    @GetMapping("/me")
    public ResponseEntity<UserMeResponse> getMe(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(userService.getMe(userDetails.getUser()));
    }
}
