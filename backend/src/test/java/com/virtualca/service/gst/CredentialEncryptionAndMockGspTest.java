package com.virtualca.service.gst;

import com.virtualca.model.gst.GstComplianceEnvironment;
import com.virtualca.model.gst.GstComplianceOutcome;
import com.virtualca.service.gst.compliance.GspProviderFactory;
import com.virtualca.service.gst.compliance.GspSpiModels.*;
import com.virtualca.service.gst.compliance.MockGspClient;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CredentialEncryptionAndMockGspTest {

    private static final String VALID_BASE64_KEY_V1 = Base64.getEncoder().encodeToString(new byte[]{
            1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16,
            17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32
    });
    private static final String VALID_HEX_KEY_V2 =
            "00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff";

    @Test
    void encryptDecrypt_roundTripNonceUniquenessAndKeyVersions() {
        CredentialEncryptionService svc = new CredentialEncryptionService(VALID_BASE64_KEY_V1, "v1", true);
        svc.init();
        assertTrue(svc.isConfigured());

        String enc1 = svc.encrypt("super-secret-gsp-key");
        String enc2 = svc.encrypt("super-secret-gsp-key");
        assertNotEquals(enc1, enc2, "Fresh GCM nonce must produce distinct ciphertexts");
        assertTrue(enc1.startsWith("v1:"));
        assertEquals("super-secret-gsp-key", svc.decrypt(enc1));
        assertEquals("super-secret-gsp-key", svc.decrypt(enc2));

        // Key rotation: decrypt v1 ciphertext when v2 is active
        CredentialEncryptionService rotated = new CredentialEncryptionService(VALID_HEX_KEY_V2, "v2", true);
        rotated.init();
        rotated.registerKeyVersion("v1", VALID_BASE64_KEY_V1);

        assertEquals("super-secret-gsp-key", rotated.decrypt(enc1));
        String encV2 = rotated.encrypt("new-secret");
        assertTrue(encV2.startsWith("v2:"));
        assertEquals("new-secret", rotated.decrypt(encV2));
    }

    @Test
    void decrypt_tamperedCiphertext_throwsSafeException() {
        CredentialEncryptionService svc = new CredentialEncryptionService(VALID_BASE64_KEY_V1, "v1", true);
        svc.init();
        String encrypted = svc.encrypt("my-api-password");
        String[] parts = encrypted.split(":");
        // Flip last character in ciphertext
        String last = parts[2];
        char flipped = last.charAt(0) == 'A' ? 'B' : 'A';
        String tampered = parts[0] + ":" + parts[1] + ":" + flipped + last.substring(1);

        assertThrows(IllegalStateException.class, () -> svc.decrypt(tampered));
        assertThrows(IllegalStateException.class, () -> svc.decrypt("malformed-payload"));
    }

    @Test
    void startupKeyValidation_missingOrInvalidKeysFailSafely() {
        CredentialEncryptionService requiredMissing = new CredentialEncryptionService("", "v1", true);
        assertThrows(IllegalStateException.class, requiredMissing::init);

        CredentialEncryptionService optionalMissing = new CredentialEncryptionService("", "v1", false);
        optionalMissing.init();
        assertFalse(optionalMissing.isConfigured());
        assertThrows(IllegalStateException.class, () -> optionalMissing.encrypt("secret"));

        CredentialEncryptionService invalidLen = new CredentialEncryptionService(
                Base64.getEncoder().encodeToString(new byte[]{1, 2, 3}), "v1", true);
        assertThrows(IllegalStateException.class, invalidLen::init);

        CredentialEncryptionService invalidFormat = new CredentialEncryptionService("not-base64-@@@", "v1", false);
        assertThrows(IllegalStateException.class, invalidFormat::init);
    }

    @Test
    void mockGspClientAndFactory_deterministicAndBlocksLiveEnvironments() {
        MockGspClient mock = new MockGspClient();
        GspProviderFactory factory = new GspProviderFactory(List.of(mock));

        assertSame(mock, factory.getClient("MOCK", GstComplianceEnvironment.MOCK));
        assertThrows(UnsupportedOperationException.class,
                () -> factory.getClient("CLEARTAX", GstComplianceEnvironment.MOCK));
        assertThrows(UnsupportedOperationException.class,
                () -> factory.getClient("NIC", GstComplianceEnvironment.SANDBOX));
        assertThrows(UnsupportedOperationException.class,
                () -> factory.getClient("NIC", GstComplianceEnvironment.PRODUCTION));
        assertThrows(IllegalArgumentException.class,
                () -> factory.getClient("MOCK", null));

        UUID orgId = UUID.randomUUID();
        assertThrows(UnsupportedOperationException.class, () -> mock.generateIrn(
                new GspAuthContext(orgId, "27AABCU9603R1ZM", GstComplianceEnvironment.SANDBOX, "MOCK", null, null, null, null),
                new GspIrnGenerateRequest(UUID.randomUUID(), "INV-01", "{}")));

        GspOperationResult validationFail = mock.generateIrn(
                new GspAuthContext(orgId, "27AABCU9603R1ZM", GstComplianceEnvironment.MOCK, "MOCK", null, null, null, null),
                new GspIrnGenerateRequest(UUID.randomUUID(), "INV-INVALID-01", "{}"));
        assertEquals(GstComplianceOutcome.FAILURE, validationFail.outcome());
        assertEquals(422, validationFail.httpStatus());
        assertEquals("MOCK_VALIDATION_FAILED", validationFail.errorCode());
        GspOperationResult okAuth = mock.testAuthentication(new GspAuthContext(
                orgId, "27AABCU9603R1ZM", GstComplianceEnvironment.MOCK, "MOCK",
                "client-1", "secret-val", "user1", "pass1"));
        assertEquals(GstComplianceOutcome.SUCCESS, okAuth.outcome());
        assertTrue(okAuth.simulated());
        assertFalse(okAuth.redactedRequest().contains("secret-val"));
        assertFalse(okAuth.redactedRequest().contains("pass1"));

        GspOperationResult failAuth = mock.testAuthentication(new GspAuthContext(
                orgId, "27AABCU9603R1ZM", GstComplianceEnvironment.MOCK, "MOCK",
                "FAIL_AUTH_CLIENT", "secret-val", "user1", "pass1"));
        assertEquals(GstComplianceOutcome.FAILURE, failAuth.outcome());
        assertEquals("MOCK_AUTH_FAILED", failAuth.errorCode());
        assertTrue(failAuth.simulated());

        GspOperationResult timeoutIrn = mock.generateIrn(
                new GspAuthContext(orgId, "27AABCU9603R1ZM", GstComplianceEnvironment.MOCK, "MOCK", null, null, null, null),
                new GspIrnGenerateRequest(UUID.randomUUID(), "INV-TIMEOUT-01", "{}"));
        assertEquals(GstComplianceOutcome.UNKNOWN, timeoutIrn.outcome());
        assertTrue(timeoutIrn.simulated());
    }

    @Test
    void indianAddressValidator_validatesPincodeAndStateConsistency() {
        assertEquals("400001", IndianAddressValidator.normalizeAndValidatePincode(" 400001 ", "Pin"));
        assertNull(IndianAddressValidator.normalizeAndValidatePincode("   ", "Pin"));
        assertThrows(IllegalArgumentException.class,
                () -> IndianAddressValidator.normalizeAndValidatePincode("000001", "Pin"));
        assertThrows(IllegalArgumentException.class,
                () -> IndianAddressValidator.normalizeAndValidatePincode("40001", "Pin"));

        String validMhGstin = "27AABCU9603R1Z" + GstinValidator.computeCheckDigit("27AABCU9603R1Z");
        assertEquals("27", IndianAddressValidator.normalizeAndValidateStateCode("27", "Org"));
        assertThrows(IllegalArgumentException.class,
                () -> IndianAddressValidator.normalizeAndValidateStateCode("98", "Org"));
        assertThrows(IllegalArgumentException.class,
                () -> IndianAddressValidator.validateStateCodeMatchesGstinIfBothPresent("29", validMhGstin, "Party"));
        assertDoesNotThrow(
                () -> IndianAddressValidator.validateStateCodeMatchesGstinIfBothPresent("27", validMhGstin, "Party"));
    }
}
