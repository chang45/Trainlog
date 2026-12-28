package org.examplexxx.trainlog.utils;

import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.AuthMapper;

/** 在事务内按用户主键加行锁，所有双用户操作统一按主键升序获取。 */
public final class UserWriteLockUtil {
    private UserWriteLockUtil() {}

    public static SysUser lock(AuthMapper users, Long id) {
        SysUser user = id == null ? null : users.lockById(id);
        if (user == null) throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        return user;
    }

    public static void lockPair(AuthMapper users, Long first, Long second) {
        if (first == null || second == null) throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        lock(users, Math.min(first, second));
        if (!first.equals(second)) lock(users, Math.max(first, second));
    }
}
