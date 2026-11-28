package com.bistrobyte.menu.service;

import com.bistrobyte.menu.dto.ItemValidationRequest;
import com.bistrobyte.menu.dto.ItemValidationResponse;
import com.bistrobyte.menu.dto.MenuItemRequest;
import com.bistrobyte.menu.dto.MenuItemResponse;
import com.bistrobyte.menu.entity.Category;
import com.bistrobyte.menu.entity.MenuItem;
import com.bistrobyte.menu.repository.MenuItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Unit tests (Mockito, no Spring) for the menu rules, especially the validation order-service relies on. */
@ExtendWith(MockitoExtension.class)
class MenuServiceTest {

    @Mock
    private MenuItemRepository repository;

    private MenuService service;

    private static MenuItem dish(long id, String code, String name, boolean available) {
        MenuItem item = new MenuItem(code, name, "", 300.0, Category.MAINS, 15, available);
        item.setItemId(id);
        return item;
    }

    @BeforeEach
    void setUp() {
        service = new MenuService(repository);
    }

    @Test
    void validationSeparatesAvailableSoldOutAndUnknownDishes() {
        when(repository.findByItemCode("m5")).thenReturn(Optional.of(dish(5, "m5", "Butter Chicken", true)));
        when(repository.findByItemCode("m3")).thenReturn(Optional.of(dish(3, "m3", "Samosa Chaat", false)));
        when(repository.findByItemCode("x99")).thenReturn(Optional.empty());

        ItemValidationResponse result = service.validateItems(new ItemValidationRequest(List.of("m5", "m3", "x99")));

        assertThat(result.isAllAvailable()).isFalse();
        assertThat(result.getValidatedItems()).containsOnlyKeys("m5");
        assertThat(result.getSoldOutItems()).containsExactly("Samosa Chaat (m3)");
        assertThat(result.getNotFoundItems()).containsExactly("x99");
    }

    @Test
    void dishesCanBeFoundByNumericIdToo() {
        when(repository.findByItemCode("5")).thenReturn(Optional.empty());
        when(repository.findById(5L)).thenReturn(Optional.of(dish(5, "m5", "Butter Chicken", true)));

        assertThat(service.getItemByIdentifier("5").getItemCode()).isEqualTo("m5");
    }

    @Test
    void emptyValidationRequestIsAllAvailableInsteadOfCrashing() {
        ItemValidationResponse result = service.validateItems(new ItemValidationRequest(null));
        assertThat(result.isAllAvailable()).isTrue();
        assertThat(result.getValidatedItems()).isEmpty();
    }

    @Test
    void unknownDishIsNotFound() {
        when(repository.findByItemCode("nope")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getItemByIdentifier("nope"))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("nope");
    }

    @Test
    void newDishIsAvailableByDefaultAndBlankCodeIsStoredAsNull() {
        when(repository.save(any(MenuItem.class))).thenAnswer(call -> call.getArgument(0));

        service.createMenuItem(new MenuItemRequest("  ", "Kesar Kulfi", "Saffron ice cream", 150.0, Category.DESSERTS, 3, null));

        ArgumentCaptor<MenuItem> saved = ArgumentCaptor.forClass(MenuItem.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getItemCode()).isNull();
        assertThat(saved.getValue().getAvailabilityStatus()).isTrue();
    }

    @Test
    void markingADishSoldOut() {
        MenuItem dal = dish(6, "m6", "Dal Makhani", true);
        when(repository.findById(6L)).thenReturn(Optional.of(dal));
        when(repository.save(dal)).thenReturn(dal);

        MenuItemResponse updated = service.updateAvailability(6L, false);

        assertThat(updated.getAvailabilityStatus()).isFalse();
    }

    @Test
    void deletingAnUnknownDishIsNotFoundAndDeletesNothing() {
        when(repository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.deleteMenuItem(99L)).isInstanceOf(NoSuchElementException.class);
        verify(repository, never()).deleteById(any());
    }
}
