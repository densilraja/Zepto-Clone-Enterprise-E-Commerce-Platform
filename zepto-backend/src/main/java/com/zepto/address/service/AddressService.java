package com.zepto.address.service;

import com.zepto.address.dto.AddressRequest;
import com.zepto.address.dto.AddressResponse;
import com.zepto.address.entity.Address;
import java.util.List;

/**
 * Saved addresses of the current user. Every method takes the user id from the security context and
 * only ever touches that user's addresses; another user's id yields 404.
 */
public interface AddressService {

  /**
   * Lists the user's addresses, default first.
   *
   * @param userId current user
   * @return addresses
   */
  List<AddressResponse> list(Long userId);

  /**
   * Returns one of the user's addresses.
   *
   * @param userId current user
   * @param addressId address id
   * @return the address
   */
  AddressResponse get(Long userId, Long addressId);

  /**
   * Adds an address. The first address always becomes the default.
   *
   * @param userId current user
   * @param request address data
   * @return the created address
   * @throws com.zepto.common.exception.BusinessException if the user already has the maximum number
   *     of addresses
   */
  AddressResponse create(Long userId, AddressRequest request);

  /**
   * Updates an address.
   *
   * @param userId current user
   * @param addressId address id
   * @param request new data
   * @return the updated address
   */
  AddressResponse update(Long userId, Long addressId, AddressRequest request);

  /**
   * Makes an address the default and clears the flag on the others.
   *
   * @param userId current user
   * @param addressId address id
   * @return the new default address
   */
  AddressResponse makeDefault(Long userId, Long addressId);

  /**
   * Deletes an address. If it was the default, the oldest remaining address becomes the default.
   *
   * @param userId current user
   * @param addressId address id
   */
  void delete(Long userId, Long addressId);

  /**
   * Loads one of the user's addresses for order placement.
   *
   * @param userId current user
   * @param addressId address id
   * @return the address entity
   */
  Address requireOwned(Long userId, Long addressId);
}
