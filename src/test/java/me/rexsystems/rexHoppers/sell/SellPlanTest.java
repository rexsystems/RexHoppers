package me.rexsystems.rexHoppers.sell;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SellPlanTest {

    @Test
    void addsUpItemsAndMoneyWithMultiplier() {
        SellPlan plan = new SellPlan();
        plan.add("M:WHEAT", 100, 2.0, 1.1);
        plan.add("M:CARROT", 10, 1.5, 1.1);
        assertEquals(110, plan.items());
        assertEquals((200 + 15) * 1.1, plan.money(), 1e-9);
    }

    @Test
    void unpricedItemsAreLeftOut() {
        SellPlan plan = new SellPlan();
        plan.add("M:DIRT", 64, 0, 1);
        assertTrue(plan.isEmpty());
    }

    @Test
    void centsRoundDown() {
        assertEquals(1.23, SellPlan.cents(1.239), 1e-9);
        assertEquals(0.0, SellPlan.cents(-5), 1e-9);
        assertEquals(0.0, SellPlan.cents(Double.NaN), 1e-9);
        assertEquals(10.1, SellPlan.cents(10.1), 1e-9);
    }
}
