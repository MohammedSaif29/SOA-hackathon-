package com.bistrobyte.order.dto;

import java.util.Map;

/**
 * GET /api/orders/stats: aggregate numbers for the public website (bestsellers, "orders served").
 * Contains no names, users or individual orders, so it is safe to expose without signing in.
 *
 * @param ordersServed  orders that were not cancelled
 * @param itemQuantities item id/code → total quantity ordered (non-cancelled orders)
 */
public record PublicStatsResponse(long ordersServed, Map<String, Integer> itemQuantities) {}
