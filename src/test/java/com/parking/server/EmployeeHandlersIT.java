package com.parking.server;

import com.parking.client.api.ResponseParser;
import com.parking.server.handler.AccountHandlers;
import com.parking.server.handler.EmployeeHandlers;
import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EmployeeHandlersIT extends MySqlIntegrationSupport {

    // File storage is an external boundary; all database calls use real MySQL.
    private final EmployeeHandlers employees = new EmployeeHandlers((files, fields, field, directory) -> "photo.jpg");
    private final Properties files = new Properties();

    @Test
    void employeeIdContainingAnApostropheIsStoredLiterally() throws Exception {
        assertEquals("success", employees.addEmployee(employee("emp'1", "O'Neil"), files));
        var listed = ResponseParser.employees(employees.allEmployees(new Properties(), files));
        assertEquals(1, listed.size());
        assertEquals("emp'1", listed.get(0).getEmpId());
        assertEquals("O'Neil", listed.get(0).getName());
        assertEquals("12 O'Connell Street", listed.get(0).getAddress());
        assertEquals("src/content/photo.jpg", listed.get(0).getPhoto());
        assertEquals("success", new AccountHandlers().employeeLogin(
                params("empid", "emp'1", "password", "employee-pass"), files));
    }

    @Test
    void duplicateEmployeeDoesNotOverwriteTheExistingEmployee() throws Exception {
        assertEquals("success", employees.addEmployee(employee("101", "Original"), files));
        assertEquals("failed", employees.addEmployee(employee("101", "Replacement"), files));
        var listed = ResponseParser.employees(employees.allEmployees(new Properties(), files));
        assertEquals(1, listed.size());
        assertEquals("Original", listed.get(0).getName());
    }

    @Test
    void sqlLookingEmployeeIdDoesNotMatchOrModifyOtherEmployees() throws Exception {
        assertEquals("success", employees.addEmployee(employee("101", "Original"), files));
        String id = "' OR '1'='1";
        assertEquals("success", employees.addEmployee(employee(id, "Literal ID"), files));
        assertEquals("success", new AccountHandlers().employeeLogin(
                params("empid", id, "password", "employee-pass"), files));
        assertEquals("failed", new AccountHandlers().employeeLogin(
                params("empid", id, "password", "wrong"), files));
        assertEquals(2, ResponseParser.employees(employees.allEmployees(new Properties(), files)).size());
    }

    private Properties employee(String id, String name) {
        return params("employeeid", id, "name", name, "fathername", "Parent", "password", "employee-pass",
                "address", "12 O'Connell Street", "mobile", "1234567890");
    }
}
