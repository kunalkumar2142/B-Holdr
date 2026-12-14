package com.bholdr.shared.events;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RiskCheckReply implements Serializable {
    @JsonProperty("transfer_id")
    private UUID transferId;

    @JsonProperty("approved")
    private boolean approved;

    @JsonProperty("reason")
    private String reason;

    public static RiskCheckReply approve(UUID transferId) {
        return new RiskCheckReply(transferId, true, null);
    }

    public static RiskCheckReply reject(UUID transferId, String reason) {
        return new RiskCheckReply(transferId, false, reason);
    }
}