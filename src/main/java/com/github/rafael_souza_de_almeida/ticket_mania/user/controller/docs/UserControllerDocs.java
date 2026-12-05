package com.github.rafael_souza_de_almeida.ticket_mania.user.controller.docs;

import com.github.rafael_souza_de_almeida.ticket_mania.user.dto.UpdateRoleDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.UUID;

@Tag(name = "Users", description = "Endpoints for user management and role administration")
@SecurityRequirement(name = "bearerAuth")
public interface UserControllerDocs {

    @Operation(
            summary = "Update user role",
            description = "Updates the access role of a specific user. Requires ADMIN privileges."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "User role updated successfully", content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid role or malformed request body", content = @Content),
            @ApiResponse(responseCode = "401", description = "Unauthorized - missing or invalid JWT token", content = @Content),
            @ApiResponse(responseCode = "403", description = "Forbidden - insufficient permissions", content = @Content),
            @ApiResponse(responseCode = "404", description = "User not found", content = @Content)
    })
    @PatchMapping(value = "/{id}/role", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Void> updateRole(
            @Parameter(description = "Unique identifier of the user", required = true)
            @PathVariable UUID id,
            @RequestBody @Valid UpdateRoleDto dto
    );
}