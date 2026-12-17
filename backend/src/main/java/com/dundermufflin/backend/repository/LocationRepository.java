package com.dundermufflin.backend.repository;

import com.dundermufflin.backend.entity.*;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface LocationRepository extends JpaRepository<Location, Long> {
    Optional<Location> findFirstByNameIgnoreCaseOrderByIdAsc(String name);
    List<Location> findByTypeIgnoreCaseOrderByIdAsc(String type);
    List<Location> findByActiveTrueOrderByIdAsc();
}
