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
        StockService service=new StockService(repo,mock(ProductRepository.class),mock(ShipmentRepository.class),catalog,mock(StockMovementRepository.class),mock(PurchaseOrderRepository.class));
        assertThrows(ApiException.class,()->service.adjust(1L,-11));
        assertEquals(10,inventory.getOnHand().intValue());
        service.adjust(1L,-3);
        assertEquals(7,inventory.getOnHand().intValue());
        verify(catalog,times(2)).lockProduct(1L);
        verify(repo).save(inventory);
    }

    @Test void staleProductFormCannotOverwriteStock() {
        InventoryRepository repo=mock(InventoryRepository.class);
        ProductRepository products=mock(ProductRepository.class);
        CatalogService catalog=mock(CatalogService.class);
        StockService stock=mock(StockService.class);
        Product product=new Product(); product.setId(1L); product.setName("Paper"); product.setSku("PAP");
        Inventory row=CatalogService.emptyInventory(1L); row.setOnHand(100); row.setReservedQuantity(30);
        when(catalog.lockProduct(1L)).thenReturn(product);
        when(stock.lockOrCreate(1L)).thenReturn(row);
        ProductManagementService service=new ProductManagementService(products,repo,catalog,stock);
        assertThrows(ApiException.class, () -> service.update(1L,new ProductManagementService.Command(
                null,"Paper",null,null,null,null,null,80,null,null,null,null)));
        verify(stock,never()).adjustStock(anyLong(),anyInt(),anyString());
        assertEquals(70,row.getAvailableQuantity());
    }
}
