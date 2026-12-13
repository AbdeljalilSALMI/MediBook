package com.medibook.repository;

import com.medibook.entity.BlockedPeriod;
import org.springframework.data.jpa.repository.*;
import java.util.List;

public interface BlockedPeriodRepository extends JpaRepository<BlockedPeriod,Long> {
    @Query("""
        select b from BlockedPeriod b
        where b.doctor.user.email = :email
        order by b.startDatetime desc
        """)
    List<BlockedPeriod> mine(String email);
}
