package com.communitybridge.persistence;

import com.communitybridge.domain.Staff;
import org.springframework.data.jpa.repository.JpaRepository;

/** Staff, read only to turn the configured identity into a caller. */
public interface StaffRepository extends JpaRepository<Staff, String> {
}
