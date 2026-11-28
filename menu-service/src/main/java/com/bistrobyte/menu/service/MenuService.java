package com.bistrobyte.menu.service;

import com.bistrobyte.menu.dto.*;
import com.bistrobyte.menu.entity.Category;
import com.bistrobyte.menu.entity.MenuItem;
import com.bistrobyte.menu.repository.MenuItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class MenuService {

    private final MenuItemRepository menuItemRepository;

    public MenuService(MenuItemRepository menuItemRepository) {
        this.menuItemRepository = menuItemRepository;
    }

    public List<MenuItemResponse> getAvailableMenu() {
        return menuItemRepository.findByAvailabilityStatus(true).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<MenuItemResponse> getAllMenu() {
        return menuItemRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<MenuItemResponse> getMenuByCategory(Category category) {
        return menuItemRepository.findByCategoryAndAvailabilityStatus(category, true).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public MenuItemResponse getItemById(Long id) {
        MenuItem item = menuItemRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Menu item not found with id: " + id));
        return mapToResponse(item);
    }

    public MenuItemResponse getItemByIdentifier(String identifier) {
        // Try finding by itemCode first (e.g. "m1"), then parse as Long ID
        Optional<MenuItem> itemOpt = menuItemRepository.findByItemCode(identifier);
        if (itemOpt.isPresent()) {
            return mapToResponse(itemOpt.get());
        }

        try {
            Long id = Long.parseLong(identifier);
            return getItemById(id);
        } catch (NumberFormatException e) {
            throw new NoSuchElementException("Menu item not found with identifier: " + identifier);
        }
    }

    // FIX: a blank itemCode ("") was stored as-is, so a second blank item violated the unique constraint.
    private String normalizeCode(String code) {
        return code == null || code.isBlank() ? null : code.trim();
    }

    @Transactional
    public MenuItemResponse createMenuItem(MenuItemRequest request) {
        MenuItem item = new MenuItem(
                normalizeCode(request.getItemCode()),
                request.getName(),
                request.getDescription(),
                request.getPrice(),
                request.getCategory(),
                request.getPrepTime(),
                request.getAvailabilityStatus() != null ? request.getAvailabilityStatus() : true
        );
        MenuItem saved = menuItemRepository.save(item);
        return mapToResponse(saved);
    }

    @Transactional
    public MenuItemResponse updateMenuItem(Long id, MenuItemRequest request) {
        MenuItem item = menuItemRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Menu item not found with id: " + id));

        item.setName(request.getName());
        item.setDescription(request.getDescription());
        item.setPrice(request.getPrice());
        item.setCategory(request.getCategory());
        if (request.getPrepTime() != null) {
            item.setPrepTime(request.getPrepTime());
        }
        if (request.getAvailabilityStatus() != null) {
            item.setAvailabilityStatus(request.getAvailabilityStatus());
        }
        if (normalizeCode(request.getItemCode()) != null) {
            item.setItemCode(normalizeCode(request.getItemCode()));
        }

        MenuItem updated = menuItemRepository.save(item);
        return mapToResponse(updated);
    }

    @Transactional
    public MenuItemResponse updateAvailability(Long id, Boolean availabilityStatus) {
        MenuItem item = menuItemRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Menu item not found with id: " + id));

        item.setAvailabilityStatus(availabilityStatus);
        MenuItem updated = menuItemRepository.save(item);
        return mapToResponse(updated);
    }

    @Transactional
    public void deleteMenuItem(Long id) {
        if (!menuItemRepository.existsById(id)) {
            throw new NoSuchElementException("Menu item not found with id: " + id);
        }
        menuItemRepository.deleteById(id);
    }

    public ItemValidationResponse validateItems(ItemValidationRequest request) {
        List<String> soldOutItems = new ArrayList<>();
        List<String> notFoundItems = new ArrayList<>();
        Map<String, MenuItemResponse> validatedItems = new HashMap<>();

        // FIX: a request without itemIdentifiers threw a NullPointerException (500)
        List<String> identifiers = request.getItemIdentifiers() != null ? request.getItemIdentifiers() : List.of();
        for (String idOrCode : identifiers) {
            try {
                MenuItemResponse item = getItemByIdentifier(idOrCode);
                if (Boolean.FALSE.equals(item.getAvailabilityStatus())) {
                    soldOutItems.add(item.getName() + " (" + idOrCode + ")");
                } else {
                    validatedItems.put(idOrCode, item);
                }
            } catch (NoSuchElementException e) {
                notFoundItems.add(idOrCode);
            }
        }

        boolean allAvailable = soldOutItems.isEmpty() && notFoundItems.isEmpty();
        return new ItemValidationResponse(allAvailable, soldOutItems, notFoundItems, validatedItems);
    }

    private MenuItemResponse mapToResponse(MenuItem item) {
        return new MenuItemResponse(
                item.getItemId(),
                item.getItemCode(),
                item.getName(),
                item.getDescription(),
                item.getPrice(),
                item.getCategory(),
                item.getPrepTime(),
                item.getAvailabilityStatus()
        );
    }
}
