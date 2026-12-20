package com.mess.Service;

import com.mess.Entity.User;

public interface UserService {

    // Register a new user
    User registerUser(User user);

    // Check if email already exists
    boolean emailExists(String email);
}