package com.bistrobyte.menu.config;

import com.bistrobyte.menu.entity.Category;
import com.bistrobyte.menu.entity.MenuItem;
import com.bistrobyte.menu.repository.MenuItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Seeds the BistroByte digital menu — a modern Indian kitchen, priced in INR.
 *
 * Item codes m3 (sold out), m4, m6, m8 and m10 are referenced by the Postman
 * collection / .http samples, so they keep the same codes and availability roles.
 *
 * Migration: databases seeded by the earlier Western menu are upgraded in place
 * (matched by item code + old dish name). Items you created yourself are never touched.
 *
 * Load-balancing demo: a second menu-service instance sharing the same database starts with
 * --app.seed-data=false so the two instances don't both try to seed at the same moment.
 */
@Component
@ConditionalOnProperty(name = "app.seed-data", havingValue = "true", matchIfMissing = true)
public class DataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataInitializer.class);

    /** Names from the previous seed; only rows still carrying one of these are replaced. */
    private static final Set<String> LEGACY_SEED_NAMES = Set.of(
            "Burrata & Heirloom Tomato", "Crispy Duck Confit", "Ribollita Tasting",
            "Dry-Aged Striploin 300g", "Wild Mushroom Risotto", "Seared Sea Bass",
            "Lamb Rack (2 cutlets)", "Tarte Tatin", "Valrhona Fondant",
            "Natural Wine — Pét-Nat", "Negroni Sbagliato", "Espresso Martini",
            "Pan-Seared Scallops"
    );

    private final MenuItemRepository menuItemRepository;

    public DataInitializer(MenuItemRepository menuItemRepository) {
        this.menuItemRepository = menuItemRepository;
    }

    static List<MenuItem> seedItems() {
        return List.of(
            // ── Starters ──
            new MenuItem("m1", "Paneer Tikka Angara", "Cottage cheese marinated in hung curd, Kashmiri chilli and mustard oil, charred in the tandoor", 345.0, Category.STARTERS, 15, true),
            new MenuItem("m2", "Mutton Seekh Kebab", "Hand-minced mutton with ginger, green chilli and garam masala, grilled on skewers over charcoal", 445.0, Category.STARTERS, 18, true),
            new MenuItem("m3", "Punjabi Samosa Chaat", "Crushed samosa, chole, sweet yoghurt, tamarind and mint chutneys — sold out, fresh batch at 6 pm", 195.0, Category.STARTERS, 8, false),
            new MenuItem("m4", "Tandoori Chicken (Half)", "Chicken on the bone marinated overnight in yoghurt and spices, smoky from the clay oven, with mint chutney", 395.0, Category.STARTERS, 25, true),
            // ── Main course ──
            new MenuItem("m5", "Murgh Makhani (Butter Chicken)", "Tandoori chicken simmered in a velvety tomato, butter and fenugreek gravy — the Old Delhi classic", 425.0, Category.MAINS, 20, true),
            new MenuItem("m6", "Dal Makhani", "Whole black lentils slow-cooked overnight on the tandoor with white butter and cream", 325.0, Category.MAINS, 10, true),
            new MenuItem("m7", "Hyderabadi Mutton Dum Biryani", "Aged basmati and tender mutton sealed in a handi and slow-cooked dum style, with mirchi ka salan and raita", 495.0, Category.MAINS, 25, true),
            new MenuItem("m8", "Paneer Butter Masala", "Soft paneer in a rich cashew-tomato makhani gravy, finished with kasuri methi", 365.0, Category.MAINS, 15, true),
            new MenuItem("m9", "Kashmiri Rogan Josh", "Slow-braised mutton in Kashmiri chilli, fennel and dry ginger, finished with fresh ginger and coriander", 475.0, Category.MAINS, 22, true),
            new MenuItem("m10", "Ghee Roast Masala Dosa", "Crisp rice-and-lentil crêpe roasted in ghee, potato masala, coconut chutney and sambar", 195.0, Category.MAINS, 12, true),
            new MenuItem("m11", "Garlic Butter Naan", "Leavened tandoor bread brushed with garlic butter and fresh coriander", 85.0, Category.MAINS, 6, true),
            // ── Desserts ──
            new MenuItem("m12", "Gulab Jamun (2 pcs)", "Warm khoya dumplings soaked in rose and cardamom syrup", 145.0, Category.DESSERTS, 5, true),
            new MenuItem("m13", "Kesar Rasmalai", "Soft chenna discs in chilled saffron-cardamom milk, topped with pistachio", 175.0, Category.DESSERTS, 5, true),
            new MenuItem("m14", "Malai Kulfi", "Slow-reduced milk frozen with saffron and pistachio, served on the stick", 165.0, Category.DESSERTS, 3, true),
            // ── Beverages ──
            new MenuItem("m15", "Masala Chai", "Assam tea brewed with milk, ginger, cardamom and clove", 95.0, Category.BEVERAGES, 5, true),
            new MenuItem("m16", "Mango Lassi", "Alphonso mango blended with chilled yoghurt and a pinch of cardamom", 145.0, Category.BEVERAGES, 4, true),
            new MenuItem("m17", "Kesar Thandai", "Chilled almond, fennel, saffron and rose milk — seasonal, back for Holi", 165.0, Category.BEVERAGES, 4, false)
        );
    }

    @Override
    @Transactional
    public void run(String... args) {
        boolean emptyDatabase = menuItemRepository.count() == 0;
        boolean legacySeedPresent = menuItemRepository.findAll().stream()
                .anyMatch(item -> LEGACY_SEED_NAMES.contains(item.getName()));
        if (!emptyDatabase && !legacySeedPresent) {
            return; // already on the current menu — respect any edits/deletions made by staff
        }

        int created = 0;
        int migrated = 0;

        for (MenuItem seed : seedItems()) {
            Optional<MenuItem> existing = menuItemRepository.findByItemCode(seed.getItemCode());
            if (existing.isEmpty()) {
                menuItemRepository.save(seed);
                created++;
            } else if (LEGACY_SEED_NAMES.contains(existing.get().getName())) {
                MenuItem item = existing.get();
                item.setName(seed.getName());
                item.setDescription(seed.getDescription());
                item.setPrice(seed.getPrice());
                item.setCategory(seed.getCategory());
                item.setPrepTime(seed.getPrepTime());
                item.setAvailabilityStatus(seed.getAvailabilityStatus());
                menuItemRepository.save(item);
                migrated++;
            }
        }

        if (created > 0 || migrated > 0) {
            logger.info("BistroByte Indian menu ready: {} items created, {} legacy seed items upgraded (prices in INR).", created, migrated);
        }
    }
}
