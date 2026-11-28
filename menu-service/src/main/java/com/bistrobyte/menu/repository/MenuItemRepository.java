package com.bistrobyte.menu.repository;

import com.bistrobyte.menu.entity.Category;
import com.bistrobyte.menu.entity.MenuItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MenuItemRepository extends JpaRepository<MenuItem, Long> {
    List<MenuItem> findByAvailabilityStatus(Boolean availabilityStatus);
    List<MenuItem> findByCategory(Category category);
    List<MenuItem> findByCategoryAndAvailabilityStatus(Category category, Boolean availabilityStatus);
    Optional<MenuItem> findByItemCode(String itemCode);
}
