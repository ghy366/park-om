package com.park.om.service;

import com.park.om.entity.SysPermission;
import com.park.om.vo.MenuVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 动态菜单构建：把用户有权访问的目录/菜单组装成树
 */
@Service
public class MenuService {

    /**
     * 组装菜单树，只保留目录(1)与菜单(2)，按钮(3)不进入菜单
     */
    public List<MenuVO> buildTree(List<SysPermission> permissions) {
        List<SysPermission> menus = permissions.stream()
                .filter(p -> p.getPermType() != null && p.getPermType() != 3)
                .filter(p -> p.getVisible() == null || p.getVisible() == 1)
                .sorted(Comparator.comparing((SysPermission p) -> p.getSort() == null ? 0 : p.getSort())
                        .thenComparing(SysPermission::getId))
                .toList();

        Map<Long, MenuVO> nodeMap = new LinkedHashMap<>();
        for (SysPermission p : menus) {
            nodeMap.put(p.getId(), toVO(p));
        }

        List<MenuVO> roots = new ArrayList<>();
        for (SysPermission p : menus) {
            MenuVO node = nodeMap.get(p.getId());
            Long parentId = p.getParentId() == null ? 0L : p.getParentId();
            if (parentId == 0L) {
                roots.add(node);
                continue;
            }
            MenuVO parent = nodeMap.get(parentId);
            if (parent != null) {
                parent.getChildren().add(node);
            } else {
                // 父级没有权限时，把子菜单提升为一级，避免菜单丢失
                roots.add(node);
            }
        }
        // 目录下没有可访问菜单时不显示该目录
        roots.removeIf(node -> node.getType() != null && node.getType() == 1 && node.getChildren().isEmpty());
        return roots;
    }

    private MenuVO toVO(SysPermission p) {
        MenuVO vo = new MenuVO();
        vo.setId(p.getId());
        vo.setParentId(p.getParentId());
        vo.setName(p.getPermName());
        vo.setPath(p.getPath());
        vo.setComponent(p.getComponent());
        vo.setIcon(p.getIcon());
        vo.setPermCode(p.getPermCode());
        vo.setType(p.getPermType());
        vo.setSort(p.getSort());
        return vo;
    }
}
