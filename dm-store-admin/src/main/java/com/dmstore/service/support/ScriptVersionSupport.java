package com.dmstore.service.support;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.dmstore.entity.Script;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.ScriptMapper;
import com.dmstore.mapper.StoreMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Objects;

/** 剧本相关写事务：先锁门店、再锁剧本、校验并原子递增版本 */
@Component
@RequiredArgsConstructor
public class ScriptVersionSupport {

    private final StoreMapper storeMapper;
    private final ScriptMapper scriptMapper;

    public Script lockAndVerify(Long storeId, Long scriptId, Integer rowVersion) {
        storeMapper.lockStore(storeId);
        Script script = scriptMapper.lockById(storeId, scriptId);
        if (script == null) {
            throw new BusinessException(ErrorCode.SCRIPT_NOT_FOUND);
        }
        if (rowVersion == null || !Objects.equals(rowVersion, script.getRowVersion())) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(),
                    "剧本已被修改，请刷新后重试（当前版本：" + script.getRowVersion() + "）");
        }
        return script;
    }

    public Script getScript(Long storeId, Long scriptId) {
        Script script = scriptMapper.selectById(scriptId);
        if (script == null || !Objects.equals(script.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.SCRIPT_NOT_FOUND);
        }
        return script;
    }

    public int bumpVersion(Long storeId, Long scriptId, int expectedVersion, LocalDateTime now) {
        int updated = scriptMapper.update(null, new LambdaUpdateWrapper<Script>()
                .eq(Script::getStoreId, storeId)
                .eq(Script::getScriptId, scriptId)
                .eq(Script::getRowVersion, expectedVersion)
                .set(Script::getUpdatedAt, now)
                .setSql("row_version = row_version + 1"));
        if (updated != 1) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(), "剧本已被修改，请刷新后重试");
        }
        return expectedVersion + 1;
    }
}
