package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.SupplierScorecardDtos.Scorecard;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;
import static com.dundermufflin.backend.service.SupplierRecommendationService.*;

class SupplierRecommendationServiceTest {
    private Scorecard score(long id,double score,int days,Integer qty) {
        return new Scorecard(id,"Supplier "+id,1L,1L,score,(double)days,score,score,score,10,10,10,days,qty,null,"ACTIVE","MEASURED",null);
    }
    @Test void deadlineAndCapacityGateBeforeWeightedRanking() {
        var result=rank(1L,Mode.URGENT,50,3,List.of(score(1,99,5,200),score(2,80,2,100),score(3,95,1,null),score(4,99,1,10)),Set.of(1L));
        assertEquals(2L,result.recommendedSupplierId());
        assertEquals(2L,result.candidates().get(0).supplier().supplierId());
        assertTrue(result.candidates().stream().filter(x->x.supplier().supplierId()==3).findFirst().orElseThrow().warnings().contains("CAPACITY_UNKNOWN"));
        assertNull(rank(1L,Mode.URGENT,50,0,List.of(score(1,99,5,100)),Set.of(1L)).recommendedSupplierId());
    }
    @Test void modeChangesTradeoff() {
        var offers=List.of(score(1,98,4,100),score(2,75,1,100));
        assertEquals(1L,rank(1L,Mode.RELIABLE,20,10,offers,Set.of(1L)).recommendedSupplierId());
        assertEquals(2L,rank(1L,Mode.URGENT,20,10,offers,Set.of(1L)).recommendedSupplierId());
    }
}
