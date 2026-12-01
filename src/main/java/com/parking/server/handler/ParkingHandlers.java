package com.parking.server.handler;

import com.parking.common.Protocol;
import com.parking.server.DbLoader;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Properties;

/** Vehicle entry / exit, tickets, booked slots and daily sale. */
public class ParkingHandlers {

    public String entry(Properties params, Properties files) throws SQLException {
        try (Connection connection = DbLoader.openConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO parking (vehicleno, vehicletype, dateofentry, employeeid, timeofentry, parkingbay, location) "
                             + "VALUES (?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, params.getProperty("vehicleno"));
            statement.setString(2, params.getProperty("vehicletype"));
            statement.setString(3, params.getProperty("dateofentry"));
            statement.setString(4, params.getProperty("empid"));
            statement.setString(5, params.getProperty("timeofentry"));
            statement.setString(6, params.getProperty("parkingbay"));
            statement.setString(7, params.getProperty("location"));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                return keys.next() ? String.valueOf(keys.getInt(1)) : Protocol.FAILED;
            }
        }
    }

    public String exit(Properties params, Properties files) throws SQLException {
        int ticketNo = Integer.parseInt(params.getProperty("ptid"));
        int rent = Integer.parseInt(params.getProperty("rent"));
        try (Connection connection = DbLoader.openConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE parking SET dateofexit = ?, timeofexit = ?, rent = ? WHERE pid = ?")) {
            statement.setString(1, params.getProperty("exitdate"));
            statement.setString(2, params.getProperty("exittime"));
            statement.setInt(3, rent);
            statement.setInt(4, ticketNo);
            return statement.executeUpdate() == 1 ? Protocol.SUCCESS : Protocol.FAILED;
        }
    }

    public String ticketInfo(Properties params, Properties files) throws SQLException {
        int ticketNo = Integer.parseInt(params.getProperty("ptid"));
        try (Connection connection = DbLoader.openConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT p.vehicleno, p.vehicletype, p.dateofentry, p.timeofentry, p.location, v.rentperhour "
                             + "FROM parking p INNER JOIN vehiclerent v ON p.vehicletype = v.vehicletype WHERE p.pid = ?")) {
            statement.setInt(1, ticketNo);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Protocol.FAILED;
                }
                return String.join(Protocol.TILDE,
                        result.getString("vehicleno"),
                        result.getString("vehicletype"),
                        result.getString("dateofentry"),
                        result.getString("timeofentry"),
                        result.getString("location"),
                        String.valueOf(result.getInt("rentperhour")));
            }
        }
    }

    public String bookedSlots(Properties params, Properties files) throws SQLException {
        StringBuilder answer = new StringBuilder();
        try (Connection connection = DbLoader.openConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT location, vehicleno, dateofentry, timeofentry, employeeid FROM parking "
                             + "WHERE parkingbay = ? AND dateofexit IS NULL AND timeofexit IS NULL")) {
            statement.setString(1, params.getProperty("parkingbay"));
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    answer.append(String.join(Protocol.HASH,
                                    result.getString("location"),
                                    result.getString("vehicleno"),
                                    result.getString("dateofentry"),
                                    result.getString("timeofentry"),
                                    result.getString("employeeid")))
                            .append(Protocol.TILDE);
                }
            }
        }
        return answer.toString();
    }

    public String dailySale(Properties params, Properties files) throws SQLException {
        String today = new SimpleDateFormat(Protocol.DATE_FORMAT).format(new Date());
        StringBuilder answer = new StringBuilder();
        try (Connection connection = DbLoader.openConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT parkingbay, SUM(rent) AS rent FROM parking WHERE dateofentry = ? GROUP BY parkingbay")) {
            statement.setString(1, today);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    answer.append(result.getString("parkingbay")).append(Protocol.FIELD)
                            .append(result.getString("rent")).append(Protocol.ROW);
                }
            }
        }
        return answer.toString();
    }
}
