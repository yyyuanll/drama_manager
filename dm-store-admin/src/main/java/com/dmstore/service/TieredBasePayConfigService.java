package com.dmstore.service;

import com.dmstore.dto.request.TieredBasePayConfigRequest;
import com.dmstore.dto.response.TieredBasePayConfigResponse;

import java.util.List;

public interface TieredBasePayConfigService {

    /** 查询当前门店的所有底薪档位（按 minSessions 升序） */
    List<TieredBasePayConfigResponse> list();

    /** 整体替换当前门店的底薪档位 */
    List<TieredBasePayConfigResponse> saveAll(TieredBasePayConfigRequest request);

    /**
     * 按 DM 当月出场次数解析对应档位底薪（分）。
     * 匹配规则：在 minSessions <= sessionCount 的档位中取 minSessions 最大的那一档；
     * 若没有任何档位满足（场次不足最低档），返回 0。
     */
    int resolveBasePay(Long storeId, int sessionCount);
}
