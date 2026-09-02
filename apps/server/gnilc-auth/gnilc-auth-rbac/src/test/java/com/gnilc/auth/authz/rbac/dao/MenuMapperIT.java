package com.gnilc.auth.authz.rbac.dao;

import com.gnilc.auth.authz.rbac.entity.bo.MenuBo;
import com.gnilc.auth.authz.rbac.entity.enums.MenuType;
import com.gnilc.auth.authz.rbac.support.RbacContainerContextInitializer;
import com.gnilc.auth.authz.rbac.support.RbacTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = RbacTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = RbacContainerContextInitializer.class)
@Transactional
class MenuMapperIT {
    @Autowired
    private MenuDao menuDao;

    @Test
    void subtreeQueryIncludesLogicallyDeletedBranchesWhenRequested() {
        MenuBo root = menu("Root", "/root", 0L);
        menuDao.insert(root);
        MenuBo deletedBridge = menu("DeletedBridge", "/root/bridge", root.getId());
        menuDao.insert(deletedBridge);
        MenuBo activeLeaf = menu("ActiveLeaf", "/root/bridge/leaf", deletedBridge.getId());
        menuDao.insert(activeLeaf);
        menuDao.deleteById(deletedBridge.getId());

        assertThat(menuDao.getSubtreeIds(root.getId(), true))
                .containsExactlyInAnyOrder(root.getId(), deletedBridge.getId(), activeLeaf.getId());
        assertThat(menuDao.getSubtreeIds(Long.MAX_VALUE, true)).isEmpty();
    }

    @Test
    void subtreeQueryExcludesLogicallyDeletedBranchesWhenNotRequested() {
        MenuBo root = menu("Root", "/root", 0L);
        menuDao.insert(root);
        MenuBo deletedBridge = menu("DeletedBridge", "/root/bridge", root.getId());
        menuDao.insert(deletedBridge);
        MenuBo activeLeaf = menu("ActiveLeaf", "/root/bridge/leaf", deletedBridge.getId());
        menuDao.insert(activeLeaf);
        menuDao.deleteById(deletedBridge.getId());

        assertThat(menuDao.getSubtreeIds(root.getId(), false))
                .containsExactly(root.getId());
    }

    private MenuBo menu(String name, String path, Long pid) {
        MenuBo menu = new MenuBo();
        menu.setPid(pid);
        menu.setType(MenuType.MENU);
        menu.setStatus(true);
        menu.setName(name);
        menu.setPath(path);
        menu.setComponent("/dashboard/index");
        menu.setOrder(1);
        menu.setTitle(name);
        return menu;
    }
}
