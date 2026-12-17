package com.dundermufflin.backend.service;
import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.repository.*;
import com.dundermufflin.backend.exception.ApiException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class StockServiceTest {
    @Test void refusesNegativeStock() {
        InventoryRepository repo=mock(InventoryRepository.class);
        CatalogService catalog=mock(CatalogService.class);
        Inventory inventory=CatalogService.emptyInventory(1L);
        inventory.setOnHand(10);
        when(repo.findById(1L)).thenReturn(Optional.of(inventory));
        StockService service=new StockService(repo,mock(ProductRepository.class),mock(ShipmentRepository.class),catalog);
        assertThrows(ApiException.class,()->service.adjust(1L,-11));
        assertEquals(10,inventory.getOnHand().intValue());
        service.adjust(1L,-3);
        assertEquals(7,inventory.getOnHand().intValue());
        verify(catalog,times(2)).lockProduct(1L);
        verify(repo).save(inventory);
    }
}
