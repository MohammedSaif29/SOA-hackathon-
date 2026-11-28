package com.bistrobyte.menu.contract;

import com.bistrobyte.menu.controller.MenuController;
import com.bistrobyte.menu.entity.Category;
import com.bistrobyte.menu.entity.MenuItem;
import com.bistrobyte.menu.repository.MenuItemRepository;
import com.bistrobyte.menu.service.MenuService;
import io.restassured.module.mockmvc.RestAssuredMockMvc;
import org.junit.jupiter.api.BeforeEach;

import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Base class for the contract tests that Spring Cloud Contract generates from ../contracts/menu-service
 * (target/generated-test-sources/contracts). The real controller and the real MenuService validation logic run;
 * only the database is replaced by a fixed three-dish menu, so the expected answers never depend on demo data.
 */
public abstract class ContractVerifierBase {

    private static final Map<String, MenuItem> MENU = Map.of(
            "m5", dish(5L, "m5", "Murgh Makhani (Butter Chicken)", 425.0, 20, true),
            "m11", dish(11L, "m11", "Garlic Butter Naan", 85.0, 6, true),
            "m3", dish(3L, "m3", "Punjabi Samosa Chaat", 195.0, 8, false));

    @BeforeEach
    void setUpMenuService() {
        MenuItemRepository repository = mock(MenuItemRepository.class);
        when(repository.findByItemCode(anyString()))
                .thenAnswer(call -> Optional.ofNullable(MENU.get(call.<String>getArgument(0))));
        when(repository.findById(anyLong())).thenReturn(Optional.empty());

        RestAssuredMockMvc.standaloneSetup(new MenuController(new MenuService(repository)));
    }

    private static MenuItem dish(Long id, String code, String name, double price, int prepTime, boolean available) {
        MenuItem item = new MenuItem(code, name, name + " (contract fixture)", price, Category.MAINS, prepTime, available);
        item.setItemId(id);
        return item;
    }
}
