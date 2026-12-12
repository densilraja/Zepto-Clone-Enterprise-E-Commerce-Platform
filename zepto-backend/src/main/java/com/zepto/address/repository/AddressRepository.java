package com.zepto.address.repository;

import com.zepto.address.entity.Address;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence for {@link Address}. Every finder is scoped to the owner. */
public interface AddressRepository extends JpaRepository<Address, Long> {

  /**
   * Lists the active addresses of a user, default first.
   *
   * @param userId owner
   * @return addresses
   */
  List<Address> findByUserIdAndActiveTrueOrderByDefaultAddressDescIdAsc(Long userId);

  /**
   * Finds an active address of a user.
   *
   * @param id address id
   * @param userId owner
   * @return the address, if it exists and belongs to the user
   */
  Optional<Address> findByIdAndUserIdAndActiveTrue(Long id, Long userId);

  /**
   * Counts the active addresses of a user.
   *
   * @param userId owner
   * @return number of addresses
   */
  long countByUserIdAndActiveTrue(Long userId);

  /**
   * Clears the default flag on all addresses of a user.
   *
   * @param userId owner
   * @return number of rows changed
   */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      "update Address a set a.defaultAddress = false where a.user.id = :userId and a.defaultAddress = true")
  int clearDefault(@Param("userId") Long userId);
}
