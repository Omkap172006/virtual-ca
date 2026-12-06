package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstItcStatutoryStatus;
import com.virtualca.model.gst.Gstr2bMatchStatus;

public class GstItcMatchUpdateRequest {

    private Gstr2bMatchStatus gstr2bMatchStatus;
    private GstItcStatutoryStatus statutoryStatus;
    private String ineligibleReason;
    private String notes;

    public Gstr2bMatchStatus getGstr2bMatchStatus() { return gstr2bMatchStatus; }
    public void setGstr2bMatchStatus(Gstr2bMatchStatus gstr2bMatchStatus) { this.gstr2bMatchStatus = gstr2bMatchStatus; }
    public GstItcStatutoryStatus getStatutoryStatus() { return statutoryStatus; }
    public void setStatutoryStatus(GstItcStatutoryStatus statutoryStatus) { this.statutoryStatus = statutoryStatus; }
    public String getIneligibleReason() { return ineligibleReason; }
    public void setIneligibleReason(String ineligibleReason) { this.ineligibleReason = ineligibleReason; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
