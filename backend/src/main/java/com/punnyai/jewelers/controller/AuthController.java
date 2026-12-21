package com.punnyai.jewelers.controller;

import com.punnyai.jewelers.common.ApiException;
import com.punnyai.jewelers.common.CryptoUtil;
import com.punnyai.jewelers.config.AppProperties;
import com.punnyai.jewelers.entity.*;
import com.punnyai.jewelers.repository.*;
import com.punnyai.jewelers.security.JwtService;
import com.punnyai.jewelers.security.UserPrincipal;
import com.punnyai.jewelers.service.AuditService;
import com.punnyai.jewelers.service.NotificationService;
import com.punnyai.jewelers.service.ViewMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AuthController {
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final AddressRepository addressRepository;
    private final WishlistRepository wishlistRepository;
    private final ProductRepository productRepository;
    private final NotificationRepository notificationRepository;
    private final SilverRateRepository silverRateRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AppProperties appProperties;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final ViewMapper viewMapper;

    public record RegisterReq(@NotBlank String fullName, @NotBlank @Email String email, String phone,
                              @NotBlank @Size(min = 8, message = "Password must be at least 8 characters") String password) {}
    public record LoginReq(@NotBlank @Email String email, @NotBlank String password) {}
    public record RefreshReq(@NotBlank String refreshToken) {}
    public record ForgotReq(@NotBlank @Email String email) {}
    public record ResetReq(@NotBlank String token, @NotBlank @Size(min = 8) String newPassword) {}
    public record ProfileReq(@NotBlank String fullName, String phone, String preferredLang) {}
    public record AddressReq(String label, @NotBlank String recipientName, @NotBlank String phone,
                             @NotBlank String line1, String line2, @NotBlank String city,
                             @NotBlank String state, @NotBlank String pincode, Boolean isDefault) {}

    @PostMapping("/auth/register")
    @Transactional
    public Map<String, Object> register(@Valid @RequestBody RegisterReq req) {
        if (userRepository.existsByEmailIgnoreCase(req.email())) {
            throw ApiException.conflict("An account with this email already exists.");
        }
        User user = userRepository.save(User.builder()
                .fullName(req.fullName().trim())
                .email(req.email().trim().toLowerCase())
                .phone(req.phone())
                .passwordHash(passwordEncoder.encode(req.password()))
                .role(User.Role.CUSTOMER)
                .active(true)
                .emailVerified(false)
                .build());
        notificationService.notifyAllChannels(
                "WELCOME:" + user.getId(), user, "ACCOUNT_CREATED",
                "Welcome to PUNNYAI JEWELERS",
                "Namaste " + user.getFullName() + ", your account is ready. Crafted in Silver. Made for Generations."
        );
        auditService.log(user, "USER_REGISTERED", "USER", String.valueOf(user.getId()), user.getEmail());
        return issueTokens(user);
    }

    @PostMapping("/auth/login")
    @Transactional
    public Map<String, Object> login(@Valid @RequestBody LoginReq req) {
        User user = userRepository.findByEmailIgnoreCase(req.email().trim())
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password."));
        if (!Boolean.TRUE.equals(user.getActive())) {
            throw ApiException.forbidden("This account is disabled. Please contact support.");
        }
        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("Invalid email or password.");
        }
        return issueTokens(user);
    }

    @PostMapping("/auth/refresh")
    @Transactional
    public Map<String, Object> refresh(@Valid @RequestBody RefreshReq req) {
        String hash = CryptoUtil.sha256Hex(req.refreshToken());
        RefreshToken rt = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> ApiException.unauthorized("Invalid refresh token."));
        if (Boolean.TRUE.equals(rt.getRevoked()) || rt.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.unauthorized("Refresh token expired or revoked.");
        }
        rt.setRevoked(true);
        refreshTokenRepository.save(rt);
        return issueTokens(rt.getUser());
    }

    @PostMapping("/auth/logout")
    @Transactional
    public Map<String, Object> logout(@RequestBody(required = false) RefreshReq req) {
        if (req != null && req.refreshToken() != null) {
            refreshTokenRepository.findByTokenHash(CryptoUtil.sha256Hex(req.refreshToken()))
                    .ifPresent(rt -> { rt.setRevoked(true); refreshTokenRepository.save(rt); });
        }
        return Map.of("status", "logged_out");
    }

    @PostMapping("/auth/forgot-password")
    @Transactional
    public Map<String, Object> forgotPassword(@Valid @RequestBody ForgotReq req) {
        userRepository.findByEmailIgnoreCase(req.email().trim()).ifPresent(u -> {
            String raw = UUID.randomUUID().toString().replace("-", "");
            resetTokenRepository.save(PasswordResetToken.builder()
                    .user(u)
                    .tokenHash(CryptoUtil.sha256Hex(raw))
                    .expiresAt(Instant.now().plus(1, ChronoUnit.HOURS))
                    .build());
            notificationService.enqueue(
                    "PWD_RESET:" + raw, u, Notification.Channel.EMAIL, "PASSWORD_RESET",
                    u.getEmail(), "Reset your PUNNYAI JEWELERS password",
                    "Reset link: " + appProperties.getFrontendUrl() + "/reset-password?token=" + raw
            );
        });
        return Map.of("message", "If an account exists for that email, a reset instruction has been queued (check notifications/logs in SIMULATED mode).");
    }

    @PostMapping("/auth/reset-password")
    @Transactional
    public Map<String, Object> resetPassword(@Valid @RequestBody ResetReq req) {
        PasswordResetToken prt = resetTokenRepository.findByTokenHash(CryptoUtil.sha256Hex(req.token()))
                .orElseThrow(() -> ApiException.badRequest("Invalid reset token."));
        if (Boolean.TRUE.equals(prt.getUsed()) || prt.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.badRequest("Reset token has expired or already been used.");
        }
        User u = prt.getUser();
        u.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        userRepository.save(u);
        prt.setUsed(true);
        resetTokenRepository.save(prt);
        return Map.of("message", "Password updated successfully. You may now sign in.");
    }

    @GetMapping("/account/me")
    public Map<String, Object> me(@AuthenticationPrincipal UserPrincipal principal) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        return viewMapper.toUserDto(user);
    }

    @PutMapping("/account/me")
    @Transactional
    public Map<String, Object> updateMe(@AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody ProfileReq req) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone());
        if (req.preferredLang() != null && List.of("en", "hi", "mr").contains(req.preferredLang())) {
            user.setPreferredLang(req.preferredLang());
        }
        userRepository.save(user);
        return viewMapper.toUserDto(user);
    }

    @GetMapping("/account/addresses")
    public List<Map<String, Object>> listAddresses(@AuthenticationPrincipal UserPrincipal principal) {
        return addressRepository.findByUserIdOrderByIsDefaultDescIdDesc(principal.getId()).stream().map(a -> {
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("id", a.getId()); m.put("label", a.getLabel()); m.put("recipientName", a.getRecipientName());
            m.put("phone", a.getPhone()); m.put("line1", a.getLine1()); m.put("line2", a.getLine2());
            m.put("city", a.getCity()); m.put("state", a.getState()); m.put("pincode", a.getPincode()); m.put("isDefault", a.getIsDefault());
            return m;
        }).toList();
    }

    @PostMapping("/account/addresses")
    @Transactional
    public Map<String, Object> addAddress(@AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody AddressReq req) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        if (Boolean.TRUE.equals(req.isDefault())) {
            addressRepository.findByUserIdOrderByIsDefaultDescIdDesc(user.getId())
                    .forEach(a -> { a.setIsDefault(false); addressRepository.save(a); });
        }
        Address a = addressRepository.save(Address.builder()
                .user(user)
                .label(req.label() == null || req.label().isBlank() ? "Home" : req.label())
                .recipientName(req.recipientName())
                .phone(req.phone())
                .line1(req.line1())
                .line2(req.line2())
                .city(req.city())
                .state(req.state())
                .pincode(req.pincode())
                .isDefault(Boolean.TRUE.equals(req.isDefault()))
                .build());
        return Map.of("id", a.getId(), "label", a.getLabel(), "recipientName", a.getRecipientName(),
                "phone", a.getPhone(), "line1", a.getLine1(), "city", a.getCity(), "state", a.getState(), "pincode", a.getPincode());
    }

    @DeleteMapping("/account/addresses/{id}")
    @Transactional
    public Map<String, Object> deleteAddress(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id) {
        Address a = addressRepository.findByIdAndUserId(id, principal.getId())
                .orElseThrow(() -> ApiException.notFound("Address not found."));
        addressRepository.delete(a);
        return Map.of("deleted", true);
    }

    @GetMapping("/account/wishlist")
    public List<Map<String, Object>> wishlist(@AuthenticationPrincipal UserPrincipal principal) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        SilverRate rate = silverRateRepository.findFirstByActiveTrueOrderByEffectiveFromDescIdDesc().orElse(null);
        return wishlistRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(w -> viewMapper.toProductCard(w.getProduct(), user, rate)).toList();
    }

    @PostMapping("/account/wishlist/{productId}")
    @Transactional
    public Map<String, Object> toggleWishlist(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long productId) {
        var existing = wishlistRepository.findByUserIdAndProductId(principal.getId(), productId);
        if (existing.isPresent()) {
            wishlistRepository.delete(existing.get());
            return Map.of("inWishlist", false);
        }
        User user = userRepository.findById(principal.getId()).orElseThrow();
        Product p = productRepository.findById(productId).orElseThrow(() -> ApiException.notFound("Product not found."));
        wishlistRepository.save(Wishlist.builder().user(user).product(p).build());
        return Map.of("inWishlist", true);
    }

    @GetMapping("/account/notifications")
    public List<Map<String, Object>> myNotifications(@AuthenticationPrincipal UserPrincipal principal) {
        return notificationRepository.findByUserIdAndChannelOrderByCreatedAtDesc(principal.getId(), Notification.Channel.IN_APP)
                .stream().map(n -> Map.<String, Object>of(
                        "id", n.getId(), "subject", n.getSubject() == null ? "" : n.getSubject(),
                        "body", n.getBody(), "eventType", n.getEventType(), "createdAt", n.getCreatedAt()
                )).toList();
    }

    private Map<String, Object> issueTokens(User user) {
        String access = jwtService.generateAccessToken(user);
        String rawRefresh = UUID.randomUUID() + "." + UUID.randomUUID();
        refreshTokenRepository.save(RefreshToken.builder()
                .user(user)
                .tokenHash(CryptoUtil.sha256Hex(rawRefresh))
                .expiresAt(Instant.now().plus(appProperties.getJwt().getRefreshExpDays(), ChronoUnit.DAYS))
                .build());
        return Map.of(
                "accessToken", access,
                "refreshToken", rawRefresh,
                "user", viewMapper.toUserDto(user)
        );
    }
}
