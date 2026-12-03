package com.upc.quadrapp.iam.domain.model.commands;

import com.upc.quadrapp.iam.domain.model.valueobjects.Roles;

/** Assigns another institutional role (ADMIN or OPERATOR) to a user. */
public record ChangeUserRoleCommand(Long userId, Roles role) {}
