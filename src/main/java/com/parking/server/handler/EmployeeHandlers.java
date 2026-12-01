package com.parking.server.handler;

import com.parking.common.Protocol;
import com.parking.server.DbLoader;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Properties;

/** Add employees and list them. */
public class EmployeeHandlers {

    /** folder where the photos are saved, relative to the folder the server runs from */
    public static final String PHOTO_DIR = "src/content";

    /** Saves an uploaded file and returns the name it was saved with. */
    @FunctionalInterface
    public interface FileSaver {
        String save(Properties files, Properties params, String field, String directory);
    }

    private final FileSaver fileSaver;

    public EmployeeHandlers(FileSaver fileSaver) {
        this.fileSaver = fileSaver;
    }

    public String addEmployee(Properties params, Properties files) throws SQLException {
        String employeeId = params.getProperty("employeeid");
        try (Connection connection = DbLoader.openConnection()) {
            try (PreparedStatement check = connection.prepareStatement("SELECT 1 FROM employee WHERE empid = ?")) {
                check.setString(1, employeeId);
                try (ResultSet result = check.executeQuery()) {
                    if (result.next()) {
                        return Protocol.FAILED;
                    }
                }
            }
            String filename = fileSaver.save(files, params, "photo", PHOTO_DIR);
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO employee (empid, name, fathername, password, photo, address, mobileno) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                statement.setString(1, employeeId);
                statement.setString(2, params.getProperty("name"));
                statement.setString(3, params.getProperty("fathername"));
                statement.setString(4, params.getProperty("password"));
                statement.setString(5, PHOTO_DIR + "/" + filename);
                statement.setString(6, params.getProperty("address"));
                statement.setString(7, params.getProperty("mobile"));
                statement.executeUpdate();
                return Protocol.SUCCESS;
            } catch (SQLIntegrityConstraintViolationException e) {
                // A concurrent request may have inserted the same ID after the initial check.
                if (e.getErrorCode() == 1062) {
                    return Protocol.FAILED;
                }
                throw e;
            }
        }
    }

    public String allEmployees(Properties params, Properties files) throws SQLException {
        StringBuilder answer = new StringBuilder();
        try (Connection connection = DbLoader.openConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT empid, name, fathername, mobileno, address, photo FROM employee");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                answer.append(String.join(Protocol.FIELD,
                                result.getString("empid"),
                                result.getString("name"),
                                result.getString("fathername"),
                                result.getString("mobileno"),
                                result.getString("address"),
                                result.getString("photo")))
                        .append(Protocol.ROW);
            }
        }
        return answer.toString();
    }
}
