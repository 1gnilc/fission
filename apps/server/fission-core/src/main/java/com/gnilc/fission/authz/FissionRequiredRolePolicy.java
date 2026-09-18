package com.gnilc.fission.authz;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gnilc.auth.authz.rbac.dao.RoleDao;
import com.gnilc.auth.authz.rbac.entity.bo.RoleBo;
import com.gnilc.auth.authz.rbac.service.RequiredRolePolicy;
import com.gnilc.fission.admin.dao.AdminDao;
import com.gnilc.fission.admin.entity.bo.AdminBo;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import org.springframework.stereotype.Component;

/**
 * 声明 Fission 身份必须保留的基础角色。
 */
@Component
public class FissionRequiredRolePolicy implements RequiredRolePolicy {
    private static final String ADMIN_ROLE = "admin";
    private static final String CUSTOMER_ROLE = "customer";

    private final AdminDao adminDao;
    private final CustomerDao customerDao;
    private final RoleDao roleDao;

    public FissionRequiredRolePolicy(AdminDao adminDao, CustomerDao customerDao, RoleDao roleDao) {
        this.adminDao = adminDao;
        this.customerDao = customerDao;
        this.roleDao = roleDao;
    }

    /** 按现存管理员或客户身份保护各自基础角色；不在此授予角色，也不以账户启用状态决定是否允许移除。 */
    @Override
    public boolean isRequired(Long userId, Long roleId) {
        if (userId == null || roleId == null) {
            return false;
        }
        RoleBo role = roleDao.selectById(roleId);
        if (role == null) {
            return false;
        }
        // 身份约束留在应用层，通用角色关系只调用策略；普通管理角色不因此成为不可移除角色。
        return switch (role.getCode()) {
            case ADMIN_ROLE -> hasAdmin(userId);
            case CUSTOMER_ROLE -> hasCustomer(userId);
            default -> false;
        };
    }

    private boolean hasAdmin(Long userId) {
        return adminDao.selectCount(Wrappers.<AdminBo>lambdaQuery()
                .eq(AdminBo::getUserId, userId)) > 0;
    }

    private boolean hasCustomer(Long userId) {
        return customerDao.selectCount(Wrappers.<CustomerBo>lambdaQuery()
                .eq(CustomerBo::getUserId, userId)) > 0;
    }
}
