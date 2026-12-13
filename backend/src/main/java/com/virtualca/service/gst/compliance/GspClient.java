package com.virtualca.service.gst.compliance;

import com.virtualca.model.gst.GstComplianceEnvironment;
import com.virtualca.service.gst.compliance.GspSpiModels.*;

/**
 * Service Provider Interface (SPI) for GST Suvidha Provider (GSP) / NIC IRP & EWB integrations.
 */
public interface GspClient {

    String getProviderCode();

    boolean isSimulated();

    default boolean supports(String providerCode, GstComplianceEnvironment environment) {
        return providerCode != null
                && getProviderCode().equalsIgnoreCase(providerCode.trim())
                && (!isSimulated() || environment == GstComplianceEnvironment.MOCK);
    }

    GspOperationResult testAuthentication(GspAuthContext context);

    GspOperationResult generateIrn(GspAuthContext context, GspIrnGenerateRequest request);

    GspOperationResult cancelIrn(GspAuthContext context, GspIrnCancelRequest request);

    GspOperationResult getIrnStatus(GspAuthContext context, String irnOrDocRef);

    GspOperationResult generateEwayBill(GspAuthContext context, GspEwbGenerateRequest request);

    GspOperationResult updateEwayBillVehicle(GspAuthContext context, GspEwbVehicleUpdateRequest request);

    GspOperationResult updateEwayBillTransporter(GspAuthContext context, GspEwbTransporterUpdateRequest request);

    GspOperationResult extendEwayBill(GspAuthContext context, GspEwbExtendRequest request);

    GspOperationResult getEwayBillStatus(GspAuthContext context, String ewbNoOrDocRef);

    GspOperationResult cancelEwayBill(GspAuthContext context, GspEwbCancelRequest request);
}
