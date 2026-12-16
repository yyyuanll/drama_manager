package com.dmstore.dto.response;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class NightOverrideResponse {
    private LocalDate openDate;
    private List<NightOverrideAmountResponse> amounts;
}
