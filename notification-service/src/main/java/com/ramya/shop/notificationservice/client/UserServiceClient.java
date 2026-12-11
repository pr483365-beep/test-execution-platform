package com.ramya.shop.notificationservice.client;

import com.ramya.shop.notificationservice.dto.UserResponse;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "user-service",
        url = "${services.user-service.url}"
)
public interface UserServiceClient {

    @GetMapping("/api/users/{userId}")
    UserResponse getUserById(
            @PathVariable("userId") Long userId
    );
}