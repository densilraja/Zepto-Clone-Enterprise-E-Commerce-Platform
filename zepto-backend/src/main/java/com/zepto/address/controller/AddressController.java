package com.zepto.address.controller;

import com.zepto.address.dto.AddressRequest;
import com.zepto.address.dto.AddressResponse;
import com.zepto.address.service.AddressService;
import com.zepto.security.AuthenticatedUser;
import com.zepto.security.CurrentUser;
import com.zepto.security.Roles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The current customer's saved addresses. USER only. */
@RestController
@RequestMapping("/api/v1/addresses")
@RequiredArgsConstructor
@PreAuthorize(Roles.USER)
@Tag(name = "Addresses", description = "My saved delivery addresses. USER only.")
public class AddressController {

  private final AddressService addressService;

  /**
   * Lists my addresses.
   *
   * @param user current user
   * @return addresses, default first
   */
  @GetMapping
  @Operation(summary = "List my addresses")
  @ApiResponse(responseCode = "200", description = "Addresses")
  public List<AddressResponse> list(@CurrentUser AuthenticatedUser user) {
    return addressService.list(user.id());
  }

  /**
   * Returns one of my addresses.
   *
   * @param user current user
   * @param addressId address id
   * @return the address
   */
  @GetMapping("/{addressId}")
  @Operation(summary = "Get one of my addresses")
  @ApiResponse(responseCode = "200", description = "Address")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND (or another user's)")
  public AddressResponse get(@CurrentUser AuthenticatedUser user, @PathVariable Long addressId) {
    return addressService.get(user.id(), addressId);
  }

  /**
   * Adds an address.
   *
   * @param user current user
   * @param request address data
   * @return 201 with {@code Location}
   */
  @PostMapping
  @Operation(summary = "Add an address")
  @ApiResponse(responseCode = "201", description = "Created")
  @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED")
  @ApiResponse(responseCode = "422", description = "BUSINESS_RULE_VIOLATION (too many)")
  public ResponseEntity<AddressResponse> create(
      @CurrentUser AuthenticatedUser user, @Valid @RequestBody AddressRequest request) {
    AddressResponse created = addressService.create(user.id(), request);
    return ResponseEntity.created(URI.create("/api/v1/addresses/" + created.id())).body(created);
  }

  /**
   * Updates an address.
   *
   * @param user current user
   * @param addressId address id
   * @param request new data
   * @return the updated address
   */
  @PutMapping("/{addressId}")
  @Operation(summary = "Update an address")
  @ApiResponse(responseCode = "200", description = "Updated")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND (or another user's)")
  public AddressResponse update(
      @CurrentUser AuthenticatedUser user,
      @PathVariable Long addressId,
      @Valid @RequestBody AddressRequest request) {
    return addressService.update(user.id(), addressId, request);
  }

  /**
   * Makes an address the default.
   *
   * @param user current user
   * @param addressId address id
   * @return the default address
   */
  @PutMapping("/{addressId}/default")
  @Operation(summary = "Make an address my default")
  @ApiResponse(responseCode = "200", description = "Updated")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
  public AddressResponse makeDefault(
      @CurrentUser AuthenticatedUser user, @PathVariable Long addressId) {
    return addressService.makeDefault(user.id(), addressId);
  }

  /**
   * Deletes an address.
   *
   * @param user current user
   * @param addressId address id
   * @return 204
   */
  @DeleteMapping("/{addressId}")
  @Operation(summary = "Delete an address")
  @ApiResponse(responseCode = "204", description = "Deleted")
  @ApiResponse(responseCode = "404", description = "RESOURCE_NOT_FOUND")
  public ResponseEntity<Void> delete(
      @CurrentUser AuthenticatedUser user, @PathVariable Long addressId) {
    addressService.delete(user.id(), addressId);
    return ResponseEntity.noContent().build();
  }
}
