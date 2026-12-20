package pedro.cost.control.domain.user.services;

import java.net.UnknownHostException;
import java.net.InetAddress;
import pedro.cost.control.security.LoginAttemptService;
import pedro.cost.control.domain.user.dtos.ChangePasswordRequest;
import pedro.cost.control.config.exceptions.ForbiddenException;
import pedro.cost.control.config.exceptions.BadRequestException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.beans.factory.annotation.Value;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import pedro.cost.control.config.exceptions.ConflictException;
import pedro.cost.control.domain.user.dtos.UserLoginRequest;
import pedro.cost.control.domain.user.dtos.UserMeResponse;
import pedro.cost.control.domain.user.dtos.UserRegisterRequest;
import pedro.cost.control.domain.user.entities.User;
import pedro.cost.control.domain.user.repositories.UserRepository;
import pedro.cost.control.security.CustomUserDetails;
import pedro.cost.control.security.JwtService;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final AuthenticationManager authenticationManager;

    private final JwtService jwtService;

    private final LoginAttemptService loginAttemptService;

    @Value("${app.registration.local-only}")
    private boolean registrationLocalOnly;

    public void register(UserRegisterRequest request, String address) {
        if (registrationLocalOnly && !isLoopback(address)) {
            throw new ForbiddenException("Novas contas só podem ser criadas no próprio computador do sistema");
        }

        if (userRepository.existsByEmail(request.email())) {
            throw new ConflictException("Email já cadastrado");
        }

        if (userRepository.existsByUsername(request.username())) {
            throw new ConflictException("Username já cadastrado");
        }

        User user = User.builder()
                .email(request.email())
                .username(request.username())
                .password(passwordEncoder.encode(request.password()))
                .build();

        userRepository.save(user);
    }

    public String login(UserLoginRequest request, String address) {
        loginAttemptService.ensureAllowed(request.email(), address);

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.email(),
                            request.password()
                    )
            );
        } catch (BadCredentialsException e) {
            loginAttemptService.recordFailure(request.email(), address);
            throw e;
        }

        loginAttemptService.recordSuccess(request.email(), address);

        User user = userRepository
                .findByEmail(request.email())
                .orElseThrow();

        return jwtService.generateToken(new CustomUserDetails(user));
    }

    @Transactional
    public String changePassword(ChangePasswordRequest request, Long userId) {
        User user = userRepository.findById(userId).orElseThrow();

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new BadRequestException("currentPassword: A senha atual está incorreta");
        }

        user.setPassword(passwordEncoder.encode(request.newPassword()));
        user.revokeTokens();
        userRepository.save(user);

        return jwtService.generateToken(new CustomUserDetails(user));
    }

    @Transactional
    public void logout(Long userId) {
        userRepository.findById(userId).ifPresent(user -> {
            user.revokeTokens();
            userRepository.save(user);
        });
    }

    private static boolean isLoopback(String address) {
        try {
            return InetAddress.getByName(address).isLoopbackAddress();
        } catch (UnknownHostException e) {
            return false;
        }
    }

    public UserMeResponse getMe(User user) {
        return new UserMeResponse(user.getEmail(), user.getUsername());
    }
}
