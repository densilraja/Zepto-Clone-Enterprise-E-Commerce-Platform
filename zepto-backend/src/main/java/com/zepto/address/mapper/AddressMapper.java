package com.zepto.address.mapper;

import com.zepto.address.dto.AddressResponse;
import com.zepto.address.entity.Address;
import org.mapstruct.Mapper;

/** Maps {@link Address} entities to API responses. */
@Mapper
public interface AddressMapper {

  /**
   * Converts an address.
   *
   * @param address the address
   * @return the response
   */
  AddressResponse toResponse(Address address);
}
