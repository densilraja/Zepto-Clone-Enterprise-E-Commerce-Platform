package com.zepto.address.service.impl;

import com.zepto.address.dto.AddressRequest;
import com.zepto.address.dto.AddressResponse;
import com.zepto.address.entity.Address;
import com.zepto.address.mapper.AddressMapper;
import com.zepto.address.repository.AddressRepository;
import com.zepto.address.service.AddressService;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.user.repository.UserRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Default {@link AddressService}. */
@Service
@RequiredArgsConstructor
public class AddressServiceImpl implements AddressService {

  /** Maximum saved addresses per user. */
  static final int MAX_ADDRESSES = 10;

  private final AddressRepository addressRepository;
  private final UserRepository userRepository;
  private final AddressMapper addressMapper;

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public List<AddressResponse> list(Long userId) {
    return addressRepository
        .findByUserIdAndActiveTrueOrderByDefaultAddressDescIdAsc(userId)
        .stream()
        .map(addressMapper::toResponse)
        .toList();
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public AddressResponse get(Long userId, Long addressId) {
    return addressMapper.toResponse(requireOwned(userId, addressId));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public AddressResponse create(Long userId, AddressRequest request) {
    long count = addressRepository.countByUserIdAndActiveTrue(userId);
    if (count >= MAX_ADDRESSES) {
      throw new BusinessException(
          ErrorCode.BUSINESS_RULE_VIOLATION,
          "You can save at most " + MAX_ADDRESSES + " addresses");
    }
    boolean makeDefault = request.defaultAddress() || count == 0;
    if (makeDefault) {
      addressRepository.clearDefault(userId);
    }
    Address address =
        Address.builder()
            .user(userRepository.getReferenceById(userId))
            .fullName(request.fullName().trim())
            .phoneNumber(request.phoneNumber())
            .houseNumber(request.houseNumber().trim())
            .street(request.street().trim())
            .landmark(request.landmark())
            .city(request.city().trim())
            .state(request.state().trim())
            .pincode(request.pincode())
            .addressType(request.addressType())
            .latitude(request.latitude())
            .longitude(request.longitude())
            .build();
    address.setDefaultAddress(makeDefault);
    return addressMapper.toResponse(addressRepository.save(address));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public AddressResponse update(Long userId, Long addressId, AddressRequest request) {
    if (request.defaultAddress()) {
      addressRepository.clearDefault(userId);
    }
    Address address = requireOwned(userId, addressId);
    address.setFullName(request.fullName().trim());
    address.setPhoneNumber(request.phoneNumber());
    address.setHouseNumber(request.houseNumber().trim());
    address.setStreet(request.street().trim());
    address.setLandmark(request.landmark());
    address.setCity(request.city().trim());
    address.setState(request.state().trim());
    address.setPincode(request.pincode());
    address.setAddressType(request.addressType());
    address.setLatitude(request.latitude());
    address.setLongitude(request.longitude());
    if (request.defaultAddress()) {
      address.setDefaultAddress(true);
    }
    return addressMapper.toResponse(address);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public AddressResponse makeDefault(Long userId, Long addressId) {
    requireOwned(userId, addressId);
    addressRepository.clearDefault(userId);
    Address address = requireOwned(userId, addressId);
    address.setDefaultAddress(true);
    return addressMapper.toResponse(address);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void delete(Long userId, Long addressId) {
    Address address = requireOwned(userId, addressId);
    boolean wasDefault = address.isDefaultAddress();
    address.setActive(false);
    address.setDefaultAddress(false);
    addressRepository.flush();
    if (wasDefault) {
      addressRepository.findByUserIdAndActiveTrueOrderByDefaultAddressDescIdAsc(userId).stream()
          .findFirst()
          .ifPresent(next -> next.setDefaultAddress(true));
    }
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public Address requireOwned(Long userId, Long addressId) {
    return addressRepository
        .findByIdAndUserIdAndActiveTrue(addressId, userId)
        .orElseThrow(() -> ResourceNotFoundException.of("Address", addressId));
  }
}
