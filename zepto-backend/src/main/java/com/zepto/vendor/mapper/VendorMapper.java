package com.zepto.vendor.mapper;

import com.zepto.vendor.dto.VendorResponse;
import com.zepto.vendor.entity.Vendor;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Maps {@link Vendor} entities to API responses. */
@Mapper
public interface VendorMapper {

  /**
   * Converts a vendor and its owner to a response.
   *
   * @param vendor the vendor, with its user loaded
   * @return the response
   */
  @Mapping(target = "ownerName", source = "user.fullName")
  @Mapping(target = "email", source = "user.email")
  @Mapping(target = "phone", source = "user.phone")
  VendorResponse toResponse(Vendor vendor);
}
