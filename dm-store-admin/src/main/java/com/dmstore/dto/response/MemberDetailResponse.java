package com.dmstore.dto.response;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
public class MemberDetailResponse extends MemberResponse {
    private String levelName;
    private Integer discountRate;
    private List<TransactionResponse> recentTransactions;
}
