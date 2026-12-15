package com.zepto.address.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.zepto.address.dto.AddressRequest;
import com.zepto.address.dto.AddressResponse;
import com.zepto.address.entity.Address;
import com.zepto.address.entity.AddressType;
import com.zepto.address.mapper.AddressMapperImpl;
import com.zepto.address.repository.AddressRepository;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.support.Entities;
import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import com.zepto.user.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit tests for {@link AddressServiceImpl} ownership, limit and default-address rules. */
@ExtendWith(MockitoExtension.class)
class AddressServiceImplTest {

  @Mock private AddressRepository addressRepository;
  @Mock private UserRepository userRepository;

  private AddressServiceImpl service;
  private User owner;

  @BeforeEach
  void setUp() {
    service = new AddressServiceImpl(addressRepository, userRepository, new AddressMapperImpl());
    owner =
        Entities.withId(
            User.builder()
                .firstName("Asha")
                .lastName("Verma")
                .email("asha@example.com")
                .phone("9876543210")
                .passwordHash("hash")
                .role(UserRole.USER)
                .build(),
            1L);
  }

  @Test
  void listReturnsActiveAddressesInOrder() {
    Address primary = address(10L, true);
    Address secondary = address(11L, false);
    given(addressRepository.findByUserIdAndActiveTrueOrderByDefaultAddressDescIdAsc(1L))
        .willReturn(List.of(primary, secondary));

    List<AddressResponse> result = service.list(1L);

    assertThat(result).hasSize(2);
    assertThat(result.getFirst().id()).isEqualTo(10L);
    assertThat(result.getFirst().defaultAddress()).isTrue();
    assertThat(result.get(1).id()).isEqualTo(11L);
  }

  @Test
  void getReturnsOwnedAddress() {
    Address address = address(10L, true);
    given(addressRepository.findByIdAndUserIdAndActiveTrue(10L, 1L))
        .willReturn(Optional.of(address));

    AddressResponse response = service.get(1L, 10L);

    assertThat(response.id()).isEqualTo(10L);
    assertThat(response.city()).isEqualTo("Bengaluru");
  }

  @Test
  void getThrowsWhenAddressMissingOrNotOwned() {
    given(addressRepository.findByIdAndUserIdAndActiveTrue(10L, 2L)).willReturn(Optional.empty());

    assertThatThrownBy(() -> service.get(2L, 10L)).isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  void createFirstAddressAutomaticallyBecomesDefaultAndTrimsFields() {
    given(addressRepository.countByUserIdAndActiveTrue(1L)).willReturn(0L);
    given(userRepository.getReferenceById(1L)).willReturn(owner);
    given(addressRepository.save(any(Address.class)))
        .willAnswer(invocation -> Entities.withId(invocation.getArgument(0), 25L));

    AddressResponse response = service.create(1L, request(false));

    verify(addressRepository).clearDefault(1L);
    assertThat(response.id()).isEqualTo(25L);
    assertThat(response.fullName()).isEqualTo("Asha Verma");
    assertThat(response.houseNumber()).isEqualTo("Flat 4B");
    assertThat(response.street()).isEqualTo("12th Main");
    assertThat(response.city()).isEqualTo("Bengaluru");
    assertThat(response.state()).isEqualTo("Karnataka");
    assertThat(response.defaultAddress()).isTrue();
  }

  @Test
  void createSubsequentNonDefaultAddressDoesNotClearDefault() {
    given(addressRepository.countByUserIdAndActiveTrue(1L)).willReturn(2L);
    given(userRepository.getReferenceById(1L)).willReturn(owner);
    given(addressRepository.save(any(Address.class)))
        .willAnswer(invocation -> Entities.withId(invocation.getArgument(0), 26L));

    AddressResponse response = service.create(1L, request(false));

    verify(addressRepository, never()).clearDefault(1L);
    assertThat(response.defaultAddress()).isFalse();
  }

  @Test
  void createSubsequentDefaultAddressClearsPreviousDefault() {
    given(addressRepository.countByUserIdAndActiveTrue(1L)).willReturn(3L);
    given(userRepository.getReferenceById(1L)).willReturn(owner);
    given(addressRepository.save(any(Address.class)))
        .willAnswer(invocation -> Entities.withId(invocation.getArgument(0), 27L));

    AddressResponse response = service.create(1L, request(true));

    verify(addressRepository).clearDefault(1L);
    assertThat(response.defaultAddress()).isTrue();
  }

  @Test
  void createRejectsWhenMaxAddressLimitReached() {
    given(addressRepository.countByUserIdAndActiveTrue(1L))
        .willReturn((long) AddressServiceImpl.MAX_ADDRESSES);

    assertThatThrownBy(() -> service.create(1L, request(false)))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("at most " + AddressServiceImpl.MAX_ADDRESSES)
        .extracting("errorCode")
        .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION);

    verify(addressRepository, never()).save(any());
  }

  @Test
  void updateModifiesFieldsAndPromotesToDefaultWhenRequested() {
    Address existing = address(10L, false);
    given(addressRepository.findByIdAndUserIdAndActiveTrue(10L, 1L))
        .willReturn(Optional.of(existing));

    AddressRequest update =
        new AddressRequest(
            "  Riya Sen ",
            "9123456789",
            "  101  ",
            " MG Road ",
            "Near Metro",
            " Pune ",
            " Maharashtra ",
            "411001",
            AddressType.OFFICE,
            true,
            new BigDecimal("18.5204303"),
            new BigDecimal("73.8567437"));

    AddressResponse response = service.update(1L, 10L, update);

    verify(addressRepository).clearDefault(1L);
    assertThat(response.fullName()).isEqualTo("Riya Sen");
    assertThat(response.houseNumber()).isEqualTo("101");
    assertThat(response.city()).isEqualTo("Pune");
    assertThat(response.addressType()).isEqualTo(AddressType.OFFICE);
    assertThat(response.defaultAddress()).isTrue();
    assertThat(response.latitude()).isEqualByComparingTo("18.5204303");
  }

  @Test
  void updateDoesNotClearDefaultWhenDefaultFlagIsFalse() {
    Address existing = address(10L, true);
    given(addressRepository.findByIdAndUserIdAndActiveTrue(10L, 1L))
        .willReturn(Optional.of(existing));

    AddressResponse response = service.update(1L, 10L, request(false));

    verify(addressRepository, never()).clearDefault(1L);
    assertThat(response.defaultAddress()).isTrue();
  }

  @Test
  void updateThrowsWhenAddressNotOwned() {
    given(addressRepository.findByIdAndUserIdAndActiveTrue(10L, 2L)).willReturn(Optional.empty());

    assertThatThrownBy(() -> service.update(2L, 10L, request(false)))
        .isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  void makeDefaultClearsOthersAndMarksTargetAsDefault() {
    Address target = address(12L, false);
    given(addressRepository.findByIdAndUserIdAndActiveTrue(12L, 1L))
        .willReturn(Optional.of(target));

    AddressResponse response = service.makeDefault(1L, 12L);

    verify(addressRepository).clearDefault(1L);
    assertThat(target.isDefaultAddress()).isTrue();
    assertThat(response.defaultAddress()).isTrue();
  }

  @Test
  void makeDefaultThrowsWhenAddressNotOwned() {
    given(addressRepository.findByIdAndUserIdAndActiveTrue(12L, 2L)).willReturn(Optional.empty());

    assertThatThrownBy(() -> service.makeDefault(2L, 12L))
        .isInstanceOf(ResourceNotFoundException.class);

    verify(addressRepository, never()).clearDefault(2L);
  }

  @Test
  void deleteNonDefaultAddressDeactivatesWithoutReassigningDefault() {
    Address nonDefault = address(15L, false);
    given(addressRepository.findByIdAndUserIdAndActiveTrue(15L, 1L))
        .willReturn(Optional.of(nonDefault));

    service.delete(1L, 15L);

    assertThat(nonDefault.isActive()).isFalse();
    assertThat(nonDefault.isDefaultAddress()).isFalse();
    verify(addressRepository).flush();
    verify(addressRepository, never()).findByUserIdAndActiveTrueOrderByDefaultAddressDescIdAsc(1L);
  }

  @Test
  void deleteDefaultAddressPromotesNextActiveAddress() {
    Address currentDefault = address(10L, true);
    Address nextAddress = address(11L, false);
    given(addressRepository.findByIdAndUserIdAndActiveTrue(10L, 1L))
        .willReturn(Optional.of(currentDefault));
    given(addressRepository.findByUserIdAndActiveTrueOrderByDefaultAddressDescIdAsc(1L))
        .willReturn(List.of(nextAddress));

    service.delete(1L, 10L);

    assertThat(currentDefault.isActive()).isFalse();
    assertThat(currentDefault.isDefaultAddress()).isFalse();
    assertThat(nextAddress.isDefaultAddress()).isTrue();
    verify(addressRepository).flush();
  }

  @Test
  void deleteThrowsWhenAddressNotOwned() {
    given(addressRepository.findByIdAndUserIdAndActiveTrue(99L, 1L)).willReturn(Optional.empty());

    assertThatThrownBy(() -> service.delete(1L, 99L)).isInstanceOf(ResourceNotFoundException.class);
  }

  private Address address(long id, boolean defaultAddress) {
    Address address =
        Entities.withId(
            Address.builder()
                .user(owner)
                .fullName("Asha Verma")
                .phoneNumber("9876543210")
                .houseNumber("Flat 4B")
                .street("12th Main")
                .landmark("Near Park")
                .city("Bengaluru")
                .state("Karnataka")
                .pincode("560038")
                .addressType(AddressType.HOME)
                .build(),
            id);
    address.setDefaultAddress(defaultAddress);
    return address;
  }

  private static AddressRequest request(boolean defaultAddress) {
    return new AddressRequest(
        "  Asha Verma ",
        "9876543210",
        " Flat 4B ",
        " 12th Main ",
        "Near Park",
        " Bengaluru ",
        " Karnataka ",
        "560038",
        AddressType.HOME,
        defaultAddress);
  }
}
