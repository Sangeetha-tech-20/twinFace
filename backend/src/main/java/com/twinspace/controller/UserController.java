package com.twinspace.controller;

import com.twinspace.dto.UserRequest;
import com.twinspace.dto.UserResponse;
import com.twinspace.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody UserRequest request) {
        return users.createUser(request);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserResponse> list() {
        return users.listUsers();
    }

    @GetMapping("/{id}")
    @PreAuthorize("@userAccess.canAccess(#p0, authentication)")
    public UserResponse get(@PathVariable Long id) {
        return users.getUser(id);
    }
}
