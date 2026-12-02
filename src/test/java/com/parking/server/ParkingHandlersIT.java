package com.parking.server;

import com.parking.client.api.ResponseParser;
import com.parking.client.model.DailySale;
import com.parking.server.handler.ParkingHandlers;
import com.parking.server.handler.RentHandlers;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParkingHandlersIT extends MySqlIntegrationSupport {

    private final ParkingHandlers parking = new ParkingHandlers();
    private final Properties files = new Properties();

    @Test
    void injectedBayNameDoesNotExposeOtherBays() throws Exception {
        assertNotEquals("failed", parking.entry(params("vehicleno", "CAR-1", "vehicletype", "Two Wheeler",
                "dateofentry", "01-12-2026", "timeofentry", "10:00", "empid", "101",
                "parkingbay", "Parking Bay A", "location", "A1"), files));
        assertEquals("", parking.bookedSlots(params("parkingbay", "' OR '1'='1"), files));
    }

    @Test
    void vehicleCanBeReadAndExitedUsingItsReturnedTicket() throws Exception {
        addRate();
        String ticket = parking.entry(entry("O'NEIL-42", "Parking Bay A", "A7", today()), files);
        var info = ResponseParser.ticketInfo(parking.ticketInfo(params("ptid", ticket), files));
        assertEquals("O'NEIL-42", info.getVehicleNo());
        assertEquals("A7", info.getLocation());
        assertEquals(20, info.getRentPerHour());
        var booked = ResponseParser.bookedSlots(parking.bookedSlots(params("parkingbay", "Parking Bay A"), files));
        assertEquals(1, booked.size());
        assertEquals("A7", booked.get(0).getLocation());
        assertEquals("success", parking.exit(exit(ticket, "40"), files));
        assertEquals("", parking.bookedSlots(params("parkingbay", "Parking Bay A"), files));
        assertEquals(40, ResponseParser.dailySales(parking.dailySale(new Properties(), files)).get(0).getSale());
    }

    @Test
    void unknownTicketFailsWithoutChangingAnExistingEntry() throws Exception {
        parking.entry(entry("CAR-1", "Parking Bay A", "A1", today()), files);
        assertEquals("failed", parking.ticketInfo(params("ptid", "2147483647"), files));
        assertEquals("failed", parking.exit(exit("2147483647", "40"), files));
        assertEquals(1, ResponseParser.bookedSlots(
                parking.bookedSlots(params("parkingbay", "Parking Bay A"), files)).size());
    }

    @Test
    void numericSqlPayloadsAreRejectedWithoutExitingTheVehicle() throws Exception {
        String ticket = parking.entry(entry("CAR-1", "Parking Bay A", "A1", today()), files);
        assertThrows(NumberFormatException.class,
                () -> parking.ticketInfo(params("ptid", ticket + " OR 1=1"), files));
        assertThrows(NumberFormatException.class, () -> parking.exit(exit(ticket + " OR 1=1", "40"), files));
        assertThrows(NumberFormatException.class, () -> parking.exit(exit(ticket, "0 OR 1=1"), files));
        assertEquals(1, ResponseParser.bookedSlots(
                parking.bookedSlots(params("parkingbay", "Parking Bay A"), files)).size());
    }

    @Test
    void dailySalesUseEntryDateAndHandleBaysWithNoExits() throws Exception {
        parking.entry(entry("CAR-1", "Parking Bay A", "A1", today()), files);
        String exited = parking.entry(entry("CAR-2", "Parking Bay B", "B1", today()), files);
        assertEquals("success", parking.exit(exit(exited, "50"), files));
        String yesterday = LocalDate.now().minusDays(1).format(DateTimeFormatter.ofPattern("dd-MM-yyyy"));
        String older = parking.entry(entry("CAR-3", "Parking Bay A", "A2", yesterday), files);
        assertEquals("success", parking.exit(exit(older, "100"), files));
        var totals = ResponseParser.dailySales(parking.dailySale(new Properties(), files)).stream()
                .collect(Collectors.toMap(DailySale::getParkingBay, DailySale::getSale));
        assertEquals(Map.of("Parking Bay A", 0, "Parking Bay B", 50), totals);
    }

    @Test
    void simultaneousEntriesReturnTheirOwnTicketNumbers() throws Exception {
        addRate();
        var executor = Executors.newFixedThreadPool(8);
        var start = new CountDownLatch(1);
        var entries = new ArrayList<Future<String[]>>();
        try {
            for (int i = 1; i <= 8; i++) {
                String vehicle = "CAR-" + i;
                String location = "A" + i;
                entries.add(executor.submit(() -> {
                    assertTrue(start.await(10, TimeUnit.SECONDS));
                    return new String[]{parking.entry(entry(vehicle, "Parking Bay A", location, today()), files), vehicle};
                }));
            }
            start.countDown();
            var ticketNumbers = new HashSet<String>();
            for (var entry : entries) {
                String[] result = entry.get(15, TimeUnit.SECONDS);
                assertTrue(ticketNumbers.add(result[0]), "Each entry must receive a distinct ticket number");
                var info = ResponseParser.ticketInfo(parking.ticketInfo(params("ptid", result[0]), files));
                assertEquals(result[1], info.getVehicleNo());
            }
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    private void addRate() throws Exception {
        assertEquals("success", new RentHandlers().addRent(
                params("vehicletype", "Two Wheeler", "rentperhour", "20"), files));
    }

    private Properties entry(String vehicle, String bay, String location, String date) {
        return params("vehicleno", vehicle, "vehicletype", "Two Wheeler", "dateofentry", date,
                "timeofentry", "10:00", "empid", "101", "parkingbay", bay, "location", location);
    }

    private Properties exit(String ticket, String rent) {
        return params("ptid", ticket, "exitdate", today(), "exittime", "12:00", "rent", rent);
    }

    private String today() {
        return LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy"));
    }
}
