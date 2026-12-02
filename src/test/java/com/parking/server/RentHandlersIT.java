package com.parking.server;

import com.parking.client.api.ResponseParser;
import com.parking.server.handler.RentHandlers;
import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RentHandlersIT extends MySqlIntegrationSupport {

    private final RentHandlers rents = new RentHandlers();
    private final Properties files = new Properties();

    @Test
    void injectedVehicleTypeCannotDeleteExistingRates() throws Exception {
        assertEquals("success", rents.addRent(params("vehicletype", "Two Wheeler", "rentperhour", "20"), files));
        assertEquals("success", rents.addRent(params("vehicletype", "Four Wheeler", "rentperhour", "50"), files));
        assertEquals("failed", rents.deleteRent(params("vehicletype", "' OR '1'='1"), files));
        assertEquals(2, ResponseParser.rents(rents.getRents(new Properties(), files)).size());
    }

    @Test
    void quotedVehicleTypeCanBeAddedReadAndDeleted() throws Exception {
        String type = "Driver's Car";
        assertEquals("success", rents.addRent(params("vehicletype", type, "rentperhour", "35"), files));
        var listed = ResponseParser.rents(rents.getRents(new Properties(), files));
        assertEquals(1, listed.size());
        assertEquals(type, listed.get(0).getVehicleType());
        assertEquals(35, listed.get(0).getRentPerHour());
        assertEquals("success", rents.deleteRent(params("vehicletype", type), files));
        assertEquals("", rents.getRents(new Properties(), files));
    }

    @Test
    void duplicateRateDoesNotOverwriteTheOriginal() throws Exception {
        assertEquals("success", rents.addRent(params("vehicletype", "Two Wheeler", "rentperhour", "20"), files));
        assertEquals("duplicate", rents.addRent(params("vehicletype", "Two Wheeler", "rentperhour", "99"), files));
        assertEquals(20, ResponseParser.rents(rents.getRents(new Properties(), files)).get(0).getRentPerHour());
    }

    @Test
    void deletingAnUnknownRateFailsWithoutCreatingData() throws Exception {
        assertEquals("failed", rents.deleteRent(params("vehicletype", "missing"), files));
        assertEquals("", rents.getRents(new Properties(), files));
    }
}
