package com.zepto.user.repository;

import com.zepto.user.entity.User;
import com.zepto.user.entity.UserRole;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence for {@link User}. */
public interface UserRepository extends JpaRepository<User, Long> {

  /**
   * Finds an account by login email.
   *
   * @param email email in lower case
   * @return the account, if any
   */
  Optional<User> findByEmail(String email);

  /**
   * Tells whether an email is taken.
   *
   * @param email email in lower case
   * @return {@code true} if an account uses it
   */
  boolean existsByEmail(String email);

  /**
   * Tells whether a phone number is taken.
   *
   * @param phone 10-digit phone number
   * @return {@code true} if an account uses it
   */
  boolean existsByPhone(String phone);

  /**
   * Tells whether any account has the role.
   *
   * @param role the role
   * @return {@code true} if at least one account has it
   */
  boolean existsByRole(UserRole role);

  /**
   * Counts accounts with a role.
   *
   * @param role the role
   * @return number of accounts
   */
  long countByRole(UserRole role);

  /**
   * Searches accounts for the admin console.
   *
   * @param role optional role filter
   * @param query optional case-insensitive match on name or email
   * @param pageable page request
   * @return one page of accounts
   */
  @Query(
      """
      select u from User u
      where (:role is null or u.role = :role)
        and (:query is null
             or lower(u.email) like lower(concat('%', :query, '%'))
             or lower(concat(u.firstName, ' ', u.lastName)) like lower(concat('%', :query, '%')))
      """)
  Page<User> search(@Param("role") UserRole role, @Param("query") String query, Pageable pageable);
}
