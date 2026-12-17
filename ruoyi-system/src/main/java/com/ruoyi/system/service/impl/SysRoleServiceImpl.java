package com.ruoyi.system.service.impl;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.annotation.DataScope;
import com.ruoyi.common.constant.UserConstants;
import com.ruoyi.common.core.domain.entity.SysRole;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.common.utils.spring.SpringUtils;
import com.ruoyi.system.domain.SysRoleDept;
import com.ruoyi.system.domain.SysRoleMenu;
import com.ruoyi.system.domain.SysUserRole;
import com.ruoyi.system.mapper.SysRoleDeptMapper;
import com.ruoyi.system.mapper.SysRoleMapper;
import com.ruoyi.system.mapper.SysRoleMenuMapper;
import com.ruoyi.system.mapper.SysUserRoleMapper;
import com.ruoyi.system.service.ISysRoleService;
import com.ruoyi.system.service.ISysUserService;
import com.ruoyi.system.service.ISysDeptService;
import com.ruoyi.system.service.ISysMenuService;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.domain.entity.SysMenu;

/**
 * 角色 业务层处理
 * 
 * @author ruoyi
 */
@Service
public class SysRoleServiceImpl implements ISysRoleService
{
    @Autowired
    private SysRoleMapper roleMapper;

    @Autowired
    private SysRoleMenuMapper roleMenuMapper;

    @Autowired
    private SysUserRoleMapper userRoleMapper;

    @Autowired
    private SysRoleDeptMapper roleDeptMapper;

    @Autowired
    private ISysUserService userService;

    @Autowired
    private ISysDeptService deptService;

    @Autowired
    private ISysMenuService menuService;

    /**
     * 根据条件分页查询角色数据
     * 
     * @param role 角色信息
     * @return 角色数据集合信息
     */
    @Override
    @DataScope(deptAlias = "d")
    public List<SysRole> selectRoleList(SysRole role)
    {
        return roleMapper.selectRoleList(role);
    }

    /**
     * 根据用户ID查询角色
     * 
     * @param userId 用户ID
     * @return 角色列表
     */
    @Override
    public List<SysRole> selectRolesByUserId(Long userId)
    {
        List<SysRole> userRoles = roleMapper.selectRolePermissionByUserId(userId);
        List<SysRole> roles = selectRoleAll();
        for (SysRole role : roles)
        {
            for (SysRole userRole : userRoles)
            {
                if (role.getRoleId().longValue() == userRole.getRoleId().longValue())
                {
                    role.setFlag(true);
                    break;
                }
            }
        }
        return roles;
    }

    /**
     * 根据用户ID查询权限
     * 
     * @param userId 用户ID
     * @return 权限列表
     */
    @Override
    public Set<String> selectRolePermissionByUserId(Long userId)
    {
        List<SysRole> perms = roleMapper.selectRolePermissionByUserId(userId);
        Set<String> permsSet = new HashSet<>();
        for (SysRole perm : perms)
        {
            if (StringUtils.isNotNull(perm))
            {
                permsSet.addAll(Arrays.asList(perm.getRoleKey().trim().split(",")));
            }
        }
        return permsSet;
    }

    /**
     * 查询所有角色
     * 
     * @return 角色列表
     */
    @Override
    public List<SysRole> selectRoleAll()
    {
        return SpringUtils.getAopProxy(this).selectRoleList(new SysRole());
    }

    /**
     * 根据用户ID获取角色选择框列表
     * 
     * @param userId 用户ID
     * @return 选中角色ID列表
     */
    @Override
    public List<Long> selectRoleListByUserId(Long userId)
    {
        return roleMapper.selectRoleListByUserId(userId);
    }

    /**
     * 通过角色ID查询角色
     * 
     * @param roleId 角色ID
     * @return 角色对象信息
     */
    @Override
    public SysRole selectRoleById(Long roleId)
    {
        return roleMapper.selectRoleById(roleId);
    }

    /**
     * 校验角色名称是否唯一
     * 
     * @param role 角色信息
     * @return 结果
     */
    @Override
    public boolean checkRoleNameUnique(SysRole role)
    {
        Long roleId = StringUtils.isNull(role.getRoleId()) ? -1L : role.getRoleId();
        SysRole info = roleMapper.checkRoleNameUnique(role.getRoleName());
        if (StringUtils.isNotNull(info) && info.getRoleId().longValue() != roleId.longValue())
        {
            return UserConstants.NOT_UNIQUE;
        }
        return UserConstants.UNIQUE;
    }

    /**
     * 校验角色权限是否唯一
     * 
     * @param role 角色信息
     * @return 结果
     */
    @Override
    public boolean checkRoleKeyUnique(SysRole role)
    {
        Long roleId = StringUtils.isNull(role.getRoleId()) ? -1L : role.getRoleId();
        SysRole info = roleMapper.checkRoleKeyUnique(role.getRoleKey());
        if (StringUtils.isNotNull(info) && info.getRoleId().longValue() != roleId.longValue())
        {
            return UserConstants.NOT_UNIQUE;
        }
        return UserConstants.UNIQUE;
    }

    /**
     * 校验角色是否允许操作
     * 
     * @param role 角色信息
     */
    @Override
    public void checkRoleAllowed(SysRole role)
    {
        if (StringUtils.isNotNull(role.getRoleId()) && role.isAdmin())
        {
            throw new ServiceException("不允许操作超级管理员角色");
        }
    }

    /**
     * 校验角色是否有数据权限
     * 
     * @param roleIds 角色id
     */
    @Override
    public void checkRoleDataScope(Long... roleIds)
    {
        if (roleIds == null) return;
        for (Long roleId : roleIds)
        {
            SysRole role = roleId == null ? null : selectRoleById(roleId);
            if (role == null || !"0".equals(role.getDelFlag())) throw new ServiceException("角色不存在", 404);
        }
        if (!SecurityUtils.isAdmin())
        {
            for (Long roleId : roleIds)
            {
                SysRole role = new SysRole();
                role.setRoleId(roleId);
                List<SysRole> roles = SpringUtils.getAopProxy(this).selectRoleList(role);
                if (StringUtils.isEmpty(roles))
                {
                    throw new ServiceException("没有权限访问角色数据！");
                }
            }
        }
    }

    /**
     * 通过角色ID查询角色使用数量
     * 
     * @param roleId 角色ID
     * @return 结果
     */
    @Override
    public int countUserRoleByRoleId(Long roleId)
    {
        return userRoleMapper.countUserRoleByRoleId(roleId);
    }

    /**
     * 新增保存角色信息
     * 
     * @param role 角色信息
     * @return 结果
     */
    @Override
    @Transactional
    public int insertRole(SysRole role)
    {
        checkRoleAllowed(role);
        validateRoleMenus(role);
        if (role.getDataScope() == null) role.setDataScope(SecurityUtils.isAdmin() ? "1" : "5");
        validateGrantScope(role, "system:role:add");
        // 新增角色信息
        roleMapper.insertRole(role);
        return insertRoleMenu(role);
    }

    /**
     * 修改保存角色信息
     * 
     * @param role 角色信息
     * @return 结果
     */
    @Override
    @Transactional
    public int updateRole(SysRole role)
    {
        validateRoleMenus(role);
        if (role.getDataScope() == null) role.setDataScope(selectRoleById(role.getRoleId()).getDataScope());
        validateGrantScope(role, "system:role:edit");
        // 修改角色信息
        roleMapper.updateRole(role);
        // 删除角色与菜单关联
        roleMenuMapper.deleteRoleMenuByRoleId(role.getRoleId());
        return insertRoleMenu(role);
    }

    /**
     * 修改角色状态
     * 
     * @param role 角色信息
     * @return 结果
     */
    @Override
    public int updateRoleStatus(SysRole role)
    {
        if (role.getRoleId() == null || !("0".equals(role.getStatus()) || "1".equals(role.getStatus())))
            throw new ServiceException("角色状态参数不合法", 400);
        return roleMapper.updateRoleStatus(role);
    }

    /**
     * 修改数据权限信息
     * 
     * @param role 角色信息
     * @return 结果
     */
    @Override
    @Transactional
    public int authDataScope(SysRole role)
    {
        if (role.getRoleId() == null || role.getDataScope() == null || !role.getDataScope().matches("[1-5]"))
            throw new ServiceException("数据范围只能为1至5", 400);
        if (role.getDeptIds() == null) throw new com.ruoyi.common.exception.ServiceException("部门权限列表不能为空，请传入数组");
        for (Long deptId : role.getDeptIds())
        {
            if (deptId == null || deptService.selectDeptById(deptId) == null) throw new ServiceException("部门不存在", 400);
            deptService.checkDeptDataScope(deptId);
        }
        validateGrantScope(role, "system:role:edit");
        // 修改角色信息
        roleMapper.updateRoleDataScope(role);
        // 删除角色与部门关联
        roleDeptMapper.deleteRoleDeptByRoleId(role.getRoleId());
        // 新增角色和部门信息（数据权限）
        return insertRoleDept(role);
    }

    /**
     * 新增角色菜单信息
     * 
     * @param role 角色对象
     */
    public int insertRoleMenu(SysRole role)
    {
        int rows = 1;
        // 新增用户与角色管理
        List<SysRoleMenu> list = new ArrayList<SysRoleMenu>();
        for (Long menuId : new java.util.LinkedHashSet<Long>(Arrays.asList(role.getMenuIds())))
        {
            SysRoleMenu rm = new SysRoleMenu();
            rm.setRoleId(role.getRoleId());
            rm.setMenuId(menuId);
            list.add(rm);
        }
        if (list.size() > 0)
        {
            rows = roleMenuMapper.batchRoleMenu(list);
        }
        return rows;
    }

    /**
     * 新增角色部门信息(数据权限)
     *
     * @param role 角色对象
     */
    public int insertRoleDept(SysRole role)
    {
        int rows = 1;
        // 新增角色与部门（数据权限）管理
        List<SysRoleDept> list = new ArrayList<SysRoleDept>();
        for (Long deptId : new java.util.LinkedHashSet<Long>(Arrays.asList(role.getDeptIds())))
        {
            SysRoleDept rd = new SysRoleDept();
            rd.setRoleId(role.getRoleId());
            rd.setDeptId(deptId);
            list.add(rd);
        }
        if (list.size() > 0)
        {
            rows = roleDeptMapper.batchRoleDept(list);
        }
        return rows;
    }

    /**
     * 通过角色ID删除角色
     * 
     * @param roleId 角色ID
     * @return 结果
     */
    @Override
    @Transactional
    public int deleteRoleById(Long roleId)
    {
        // 删除角色与菜单关联
        roleMenuMapper.deleteRoleMenuByRoleId(roleId);
        // 删除角色与部门关联
        roleDeptMapper.deleteRoleDeptByRoleId(roleId);
        return roleMapper.deleteRoleById(roleId);
    }

    /**
     * 批量删除角色信息
     * 
     * @param roleIds 需要删除的角色ID
     * @return 结果
     */
    @Override
    @Transactional
    public int deleteRoleByIds(Long[] roleIds)
    {
        for (Long roleId : roleIds)
        {
            checkRoleAllowed(new SysRole(roleId));
            checkRoleDataScope(roleId);
            SysRole role = selectRoleById(roleId);
            if (countUserRoleByRoleId(roleId) > 0)
            {
                throw new ServiceException(String.format("%1$s已分配,不能删除", role.getRoleName()));
            }
        }
        // 删除角色与菜单关联
        roleMenuMapper.deleteRoleMenu(roleIds);
        // 删除角色与部门关联
        roleDeptMapper.deleteRoleDept(roleIds);
        return roleMapper.deleteRoleByIds(roleIds);
    }

    /**
     * 取消授权用户角色
     * 
     * @param userRole 用户和角色关联信息
     * @return 结果
     */
    @Override
    public int deleteAuthUser(SysUserRole userRole)
    {
        checkAssignment(userRole.getRoleId(), new Long[] { userRole.getUserId() }, false);
        return userRoleMapper.deleteUserRoleInfo(userRole);
    }

    /**
     * 批量取消授权用户角色
     * 
     * @param roleId 角色ID
     * @param userIds 需要取消授权的用户数据ID
     * @return 结果
     */
    @Override
    public int deleteAuthUsers(Long roleId, Long[] userIds)
    {
        checkAssignment(roleId, userIds, false);
        return userRoleMapper.deleteUserRoleInfos(roleId, userIds);
    }

    /**
     * 批量选择授权用户角色
     * 
     * @param roleId 角色ID
     * @param userIds 需要授权的用户数据ID
     * @return 结果
     */
    @Override
    @Transactional
    public int insertAuthUsers(Long roleId, Long[] userIds)
    {
        checkAssignment(roleId, userIds, true);
        // 新增用户与角色管理
        List<SysUserRole> list = new ArrayList<SysUserRole>();
        for (Long userId : new java.util.LinkedHashSet<Long>(Arrays.asList(userIds)))
        {
            SysUserRole ur = new SysUserRole();
            ur.setUserId(userId);
            ur.setRoleId(roleId);
            list.add(ur);
        }
        userRoleMapper.batchUserRoleIdempotent(list);
        return 1;
    }

    /** Validate the entire batch before any write, including targets omitted by the filtered UI. */
    private void checkAssignment(Long roleId, Long[] userIds, boolean assigning)
    {
        if (roleId == null || userIds == null || userIds.length == 0 || userIds.length > 500)
            throw new ServiceException("请选择1至500个用户和有效角色", 400);
        checkRoleAllowed(new SysRole(roleId));
        checkRoleDataScope(roleId);
        SysRole role = selectRoleById(roleId);
        if (assigning && !"0".equals(role.getStatus())) throw new ServiceException("停用角色不能分配用户", 400);
        if (assigning) checkRoleGrant("system:role:edit", roleId);
        for (Long userId : userIds)
        {
            SysUser user = userId == null ? null : userService.selectUserById(userId);
            if (user == null || !"0".equals(user.getDelFlag())) throw new ServiceException("用户不存在", 404);
            userService.checkUserAllowed(user);
            userService.checkUserDataScope(userId);
        }
    }

    @Override
    public void checkRoleGrant(String permission, Long... roleIds)
    {
        checkRoleDataScope(roleIds);
        if (roleIds == null) return;
        for (Long roleId : roleIds)
        {
            SysRole role = selectRoleById(roleId);
            checkRoleAllowed(role);
            if (!"0".equals(role.getStatus())) throw new ServiceException("停用角色不能分配用户", 400);
            requireOwnedPermissions(menuService.selectMenuPermsByRoleId(roleId));
            validateGrantScope(role, permission);
        }
    }

    private void validateRoleMenus(SysRole role)
    {
        if (role.getMenuIds() == null || role.getMenuIds().length > 5000)
            throw new ServiceException("请传入有效的菜单权限数组（最多5000项）", 400);
        Set<String> permissions = new HashSet<>();
        for (Long menuId : role.getMenuIds())
        {
            SysMenu menu = menuId == null ? null : menuService.selectMenuById(menuId);
            if (menu == null) throw new ServiceException("菜单不存在", 404);
            if (StringUtils.isNotBlank(menu.getPerms()))
                permissions.addAll(Arrays.asList(menu.getPerms().split(",")));
        }
        requireOwnedPermissions(permissions);
    }

    /** Role management permission does not confer authority to grant unrelated permissions. */
    private void requireOwnedPermissions(Set<String> permissions)
    {
        if (SecurityUtils.isAdmin()) return;
        Set<String> owned = SecurityUtils.getLoginUser().getPermissions();
        for (String permission : permissions)
        {
            if (StringUtils.isNotBlank(permission) && (owned == null || !owned.contains(permission.trim())))
                throw new ServiceException("不能授予超出当前账号范围的菜单权限", 403);
        }
    }

    /** Dynamic scopes follow all > department descendants > department > self.
     * Custom scopes are checked department by department through the current data filter. */
    private void validateGrantScope(SysRole target, String permission)
    {
        String desired = target.getDataScope();
        if (desired == null || !desired.matches("[1-5]")) throw new ServiceException("数据范围只能为1至5", 400);
        if (SecurityUtils.isAdmin()) return;
        boolean all = false, descendants = false, department = false;
        for (SysRole owned : SecurityUtils.getLoginUser().getUser().getRoles())
        {
            if (!"0".equals(owned.getStatus())) continue;
            Set<String> permissions = owned.getPermissions();
            if (permissions == null || !permissions.contains(permission)) continue;
            all |= "1".equals(owned.getDataScope());
            descendants |= "4".equals(owned.getDataScope());
            department |= "3".equals(owned.getDataScope());
        }
        if (all) return;
        if ("2".equals(desired))
        {
            Long[] deptIds = target.getDeptIds();
            if (deptIds == null && target.getRoleId() != null)
                deptIds = deptService.selectDeptListByRoleId(target.getRoleId()).toArray(new Long[0]);
            if (deptIds == null) throw new ServiceException("请传入自定义数据范围的部门数组", 400);
            for (Long deptId : deptIds)
            {
                if (deptId == null || deptService.selectDeptById(deptId) == null) throw new ServiceException("部门不存在", 404);
                deptService.checkDeptDataScope(deptId);
            }
            return;
        }
        if ("5".equals(desired) || "3".equals(desired) && (department || descendants)
                || "4".equals(desired) && descendants) return;
        throw new ServiceException("不能授予超出当前账号范围的数据权限", 403);
    }
}
