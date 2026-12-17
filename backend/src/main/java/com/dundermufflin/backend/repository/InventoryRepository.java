package com.dundermufflin.backend.repository;

import com.dundermufflin.backend.entity.*;
import org.springframework.data.jpa.repository.*;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {
}
