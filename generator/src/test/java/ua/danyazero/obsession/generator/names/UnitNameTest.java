package ua.danyazero.obsession.generator.names;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.plan.Address;
import ua.danyazero.obsession.plan.BoundaryId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class UnitNameTest {

    private static final UnitName COMPONENT = UnitName.of("k3f9a");

    @Test
    void component_isItsHash() {
        assertEquals("k3f9a", COMPONENT.value());
    }

    @Test
    void eachNestedUnit_addsASegmentWithTheBoundaryId() {
        var id = new BoundaryId(2);

        assertEquals("k3f9a_i2", COMPONENT.row(id).value());
        assertEquals("k3f9a_e2", COMPONENT.empty(id).value());
        assertEquals("k3f9a_t2", COMPONENT.whenTrue(id).value());
        assertEquals("k3f9a_f2", COMPONENT.whenFalse(id).value());
        assertEquals("k3f9a_s2", COMPONENT.slot(id).value());
    }

    @Test
    void path_hasOneSegmentForEachLevel() {
        assertEquals("k3f9a_i2_t0", COMPONENT.row(new BoundaryId(2)).whenTrue(new BoundaryId(0)).value());
    }

    @Test
    void namesInTheBundle_comeFromTheUnitName() {
        var row = COMPONENT.row(new BoundaryId(1));

        assertEquals("U_k3f9a_i1", row.function());
        assertEquals("T_k3f9a_i1", row.template());
        assertEquals("D_k3f9a_i1", row.descriptor());
        assertEquals("k3f9a_i1$click$3", row.handler("click", new Address(3)));
    }

    @Test
    void pathThroughARow_anEmptyView_aBranch_orASlotContent_isCreatedPath() {
        assertFalse(COMPONENT.isCreatedPath());
        assertTrue(COMPONENT.slot(new BoundaryId(1)).isCreatedPath());
        assertTrue(COMPONENT.row(new BoundaryId(0)).isCreatedPath());
        assertTrue(COMPONENT.empty(new BoundaryId(0)).isCreatedPath());
        assertTrue(COMPONENT.whenTrue(new BoundaryId(0)).isCreatedPath());
        assertTrue(COMPONENT.whenFalse(new BoundaryId(12)).slot(new BoundaryId(0)).isCreatedPath());
    }

    @Test
    void name_thatIsNotAHashAndAPath_isRejected() {
        for (var value : new String[] {"", "3abc", "K3f9a", "k3f9a_x1", "k3f9a_i", "k3f9a-i1"}) {
            assertThrows(IllegalArgumentException.class, () -> new UnitName(value), value);
        }
    }
}
