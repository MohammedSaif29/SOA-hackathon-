package com.bistrobyte.order.config;

import com.bistrobyte.order.entity.*;
import com.bistrobyte.order.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Seeds sample multi-channel orders using the Indian menu (prices in INR).
 * Order IDs ORD-8841 … ORD-8846 are kept because the Postman collection uses them.
 *
 * Migration: seeded orders that still contain dishes from the earlier Western menu
 * are rewritten in place. Orders placed through the API are never touched.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataInitializer.class);

    private static final Set<String> LEGACY_DISH_NAMES = Set.of(
            "Burrata & Heirloom Tomato", "Crispy Duck Confit", "Ribollita Tasting",
            "Dry-Aged Striploin 300g", "Wild Mushroom Risotto", "Seared Sea Bass",
            "Lamb Rack (2 cutlets)", "Tarte Tatin", "Valrhona Fondant",
            "Natural Wine — Pét-Nat", "Negroni Sbagliato", "Espresso Martini"
    );

    private final OrderRepository orderRepository;

    public DataInitializer(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    private static Order order(String id, Long userId, String customer, Channel channel, String table,
                               OrderStatus status, int minutesAgo, Object[]... lines) {
        Order o = new Order(id, userId, customer, channel, table, 0.0, status, LocalDateTime.now().minusMinutes(minutesAgo));
        double total = 0.0;
        for (Object[] l : lines) {
            String itemId = (String) l[0];
            String name = (String) l[1];
            int qty = (Integer) l[2];
            double price = (Double) l[3];
            o.addItem(new OrderItem(itemId, name, qty, price, qty * price));
            total += qty * price;
        }
        o.setTotalAmount(total);
        return o;
    }

    private static Object[] line(String itemId, String name, int qty, double price) {
        return new Object[]{itemId, name, qty, price};
    }

    static List<Order> seedOrders() {
        List<Order> orders = new ArrayList<>();
        // Dine-in, cooking now
        orders.add(order("ORD-8841", 101L, "Rohan Kapoor", Channel.DINE_IN, "T-04", OrderStatus.PREPARING, 14,
                line("m7", "Hyderabadi Mutton Dum Biryani", 2, 495.0),
                line("m6", "Dal Makhani", 1, 325.0)));
        // Delivery, waiting for the rider
        orders.add(order("ORD-8842", 102L, "Fatima Sheikh", Channel.DELIVERY, null, OrderStatus.READY, 28,
                line("m5", "Murgh Makhani (Butter Chicken)", 1, 425.0),
                line("m11", "Garlic Butter Naan", 4, 85.0)));
        // Takeaway, waiting for the kitchen
        orders.add(order("ORD-8843", 103L, "Vikram Reddy", Channel.TAKEAWAY, null, OrderStatus.PENDING, 3,
                line("m2", "Mutton Seekh Kebab", 1, 445.0),
                line("m16", "Mango Lassi", 2, 145.0)));
        // Dine-in, just ordered (seeded customer account, user id 4)
        orders.add(order("ORD-8844", 4L, "Ananya Iyer", Channel.DINE_IN, "T-07", OrderStatus.PENDING, 1,
                line("m1", "Paneer Tikka Angara", 1, 345.0),
                line("m8", "Paneer Butter Masala", 1, 365.0),
                line("m11", "Garlic Butter Naan", 3, 85.0),
                line("m15", "Masala Chai", 2, 95.0)));
        // Delivery, on the road
        orders.add(order("ORD-8845", 104L, "Arjun Nair", Channel.DELIVERY, null, OrderStatus.DISPATCHED, 45,
                line("m9", "Kashmiri Rogan Josh", 1, 475.0),
                line("m12", "Gulab Jamun (2 pcs)", 2, 145.0)));
        // Dine-in, finished
        orders.add(order("ORD-8846", 105L, "Meera Joshi", Channel.DINE_IN, "T-02", OrderStatus.COMPLETED, 90,
                line("m10", "Ghee Roast Masala Dosa", 2, 195.0),
                line("m13", "Kesar Rasmalai", 2, 175.0),
                line("m17", "Kesar Thandai", 1, 165.0)));
        return orders;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (orderRepository.count() == 0) {
            List<Order> seeds = seedOrders();
            orderRepository.saveAll(seeds);
            logger.info("Seeded {} sample BistroByte orders (Indian menu, INR).", seeds.size());
            return;
        }

        int migrated = 0;
        for (Order seed : seedOrders()) {
            Optional<Order> existing = orderRepository.findById(seed.getOrderId());
            if (existing.isEmpty()) {
                continue;
            }
            Order o = existing.get();
            boolean legacy = o.getItems().stream().anyMatch(i -> LEGACY_DISH_NAMES.contains(i.getName()));
            if (!legacy) {
                continue;
            }
            o.setUserId(seed.getUserId());
            o.setCustomerName(seed.getCustomerName());
            o.setChannel(seed.getChannel());
            o.setTableNumber(seed.getTableNumber());
            o.setStatus(seed.getStatus());
            o.setCreatedAt(seed.getCreatedAt());
            o.setTotalAmount(seed.getTotalAmount());
            o.getItems().clear(); // orphanRemoval deletes the old lines
            for (OrderItem item : new ArrayList<>(seed.getItems())) {
                o.addItem(new OrderItem(item.getItemId(), item.getName(), item.getQuantity(), item.getPrice(), item.getSubtotal()));
            }
            orderRepository.save(o);
            migrated++;
        }
        if (migrated > 0) {
            logger.info("Upgraded {} legacy sample orders to the Indian menu (INR).", migrated);
        }
    }
}
