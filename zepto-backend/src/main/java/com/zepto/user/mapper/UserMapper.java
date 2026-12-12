package com.zepto.user.mapper;

import com.zepto.user.dto.UserResponse;
import com.zepto.user.entity.User;
import org.mapstruct.Mapper;

/** Maps {@link User} entities to API responses. */
@Mapper
public interface UserMapper {

  /**
   * Converts an account to its public view.
   *
   * @param user the account
   * @return the response
   */
  UserResponse toResponse(User user);
}
