package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.entity.SysUser;

import java.util.List;

/**
 * 用户数据访问。SQL 全部在 resources/mapper/AuthMapper.xml。
 */
public interface AuthMapper {

    /** 按用户名查用户（登录用） */
    SysUser findByUsername(String username);

    /** 按 id 查用户 */
    SysUser findById(Long id);

    /** 业务事务按用户串行写入，先锁用户再锁业务记录。 */
    SysUser lockById(@Param("id") Long id);

    /** 登录成功后更新最后登录时间和累计登录次数 */
    int updateLoginInfo(SysUser user);

    /**
     * 仅在账号仍启用且密码版本未变化时，原子替换密码并递增版本。
     *
     * @param id 当前登录用户编号
     * @param version 本次请求通过鉴权时的密码版本
     * @param passwordHash 新密码的哈希值
     * @return 成功更新的行数，零表示账号状态或版本已变化
     */
    int changePassword(@Param("id") Long id, @Param("version") int version,
                       @Param("passwordHash") String passwordHash);

    /** 保存个人资料（年龄、性别） */
    int updateProfile(SysUser user);
    /** 更新当前用户头像 */
    int updateAvatar(@Param("id") Long id, @Param("avatarUrl") String avatarUrl, @Param("profileVersion") Integer profileVersion);

    /** 插入用户（初始化演示账号用），回填自增 id */
    int insert(SysUser user);

    /** 按用户名 / 昵称模糊搜索，排除自己 */
    List<SysUser> searchUsers(@Param("keyword") String keyword,
                              @Param("excludeUserId") Long excludeUserId,
                              @Param("limit") int limit);

    /** 管理员：用户列表 */
    List<SysUser> findAllUsers(@Param("keyword") String keyword);

    /** 管理员：启用/禁用 */
    int updateEnabled(@Param("id") Long id, @Param("enabled") Integer enabled);
    int updateRole(@Param("id") Long id, @Param("role") String role);
}
