package com.ramya.shop.userservice.service;

import com.ramya.shop.userservice.dto.UserRequest;
import com.ramya.shop.userservice.dto.UserResponse;
import com.ramya.shop.userservice.entity.User;
import com.ramya.shop.userservice.exception.DuplicateEmailException;
import com.ramya.shop.userservice.exception.UserNotFoundException;
import com.ramya.shop.userservice.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    public UserResponse createUser(UserRequest request) {

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateEmailException(
                    "Email already registered: " + request.getEmail()
            );
        }

        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());

        User savedUser = userRepository.save(user);

        return convertToResponse(savedUser);
    }

    private UserResponse convertToResponse(User user) {

        return UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .createdAt(user.getCreatedAt())
                .build();
    }

    public UserResponse getUserById(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(
                        "User not found with ID: " + userId
                ));

        return convertToResponse(user);
    }
}