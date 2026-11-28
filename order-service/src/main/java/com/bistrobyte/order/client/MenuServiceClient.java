package com.bistrobyte.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "menu-service")
public interface MenuServiceClient {

    @PostMapping("/api/menu/validate-items")
    ItemValidationResponseDto validateItems(@RequestBody ItemValidationRequestDto request);

    @GetMapping("/api/menu/{id}")
    MenuItemDto getItemById(@PathVariable("id") String id);
}
