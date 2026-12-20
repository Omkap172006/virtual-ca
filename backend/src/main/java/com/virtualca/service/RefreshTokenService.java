package com.virtualca.service;

import com.virtualca.model.RefreshToken;
import com.virtualca.model.User;
import com.virtualca.repository.RefreshTokenRepository;
import com.virtualca.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final long refreshExpirationMs;

    public record IssuedRefreshToken(String rawToken, UUID userId, OffsetDateTime expiresAt) {}

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            UserRepository userRepository,
            @Value("${jwt.refreshExpirationMs:604800000}") long refreshExpirationMs) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    public long getRefreshExpirationMs() {
        return refreshExpirationMs;
    }

    @Transactional
    public IssuedRefreshToken issueNewFamily(UUID userId) {
        UUID familyId = UUID.randomUUID();
        return createToken(userId, familyId);
    }

    @Transactional(noRollbackFor = BadCredentialsException.class)
    public IssuedRefreshToken rotate(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new BadCredentialsException("Refresh token is required");
        }
        String hash = sha256Hex(rawRefreshToken);
        OffsetDateTime now = OffsetDateTime.now();

        RefreshToken existing = refreshTokenRepository.findByTokenHashForUpdate(hash)
                .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));

        if (existing.isRevoked()) {
            if (existing.getReplacedByHash() != null) {
                log.warn("Refresh token reuse detected for user {} family {}", existing.getUserId(), existing.getTokenFamilyId());
                refreshTokenRepository.revokeFamily(existing.getTokenFamilyId(), now, "REUSE_DETECTED");
            }
            throw new BadCredentialsException("Refresh token has been revoked");
        }

        if (existing.isExpired(now)) {
            existing.setRevokedAt(now);
            existing.setRevokedReason("EXPIRED");
            refreshTokenRepository.save(existing);
            throw new BadCredentialsException("Refresh token has expired");
        }

        User user = userRepository.findById(existing.getUserId())
                .orElseThrow(() -> new BadCredentialsException("User not found"));
        if (!user.isActive()) {
            refreshTokenRepository.revokeAllForUser(user.getId(), now, "USER_INACTIVE");
            throw new BadCredentialsException("User account is inactive");
        }

        IssuedRefreshToken next = createToken(existing.getUserId(), existing.getTokenFamilyId());
        existing.setRevokedAt(now);
        existing.setRevokedReason("ROTATED");
        existing.setReplacedByHash(sha256Hex(next.rawToken()));
        refreshTokenRepository.save(existing);
        return next;
    }

    @Transactional
    public void revoke(String rawRefreshToken, String reason) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String hash = sha256Hex(rawRefreshToken);
        refreshTokenRepository.findByTokenHashForUpdate(hash).ifPresent(token -> {
            if (!token.isRevoked()) {
                token.setRevokedAt(OffsetDateTime.now());
                token.setRevokedReason(reason != null ? reason : "LOGOUT");
                refreshTokenRepository.save(token);
            }
        });
    }

    @Transactional
    public int revokeAllForUser(UUID userId, String reason) {
        if (userId == null) {
            return 0;
        }
        return refreshTokenRepository.revokeAllForUser(userId, OffsetDateTime.now(), reason != null ? reason : "LOGOUT_ALL");
    }

    private IssuedRefreshToken createToken(UUID userId, UUID familyId) {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        OffsetDateTime expiresAt = OffsetDateTime.now().plusNanos(refreshExpirationMs * 1_000_000L);

        RefreshToken entity = new RefreshToken();
        entity.setUserId(userId);
        entity.setTokenHash(sha256Hex(raw));
        entity.setTokenFamilyId(familyId);
        entity.setExpiresAt(expiresAt);
        entity.setCreatedAt(OffsetDateTime.now());
        refreshTokenRepository.save(entity);

        return new IssuedRefreshToken(raw, userId, expiresAt);
    }

    public static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}
