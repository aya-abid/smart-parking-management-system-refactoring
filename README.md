# Smart Parking Management System

A JavaFX desktop application refactored by **Aya Abid** from
[Yogesh Bhalla's Swing project](https://github.com/yogesh-bhalla/smart-parking-management-system).

Administrators manage hourly rates, employee accounts, and daily sales. Employees record vehicle
entries and exits, view occupied slots, and print parking tickets. Bay A has 50 slots for two
wheelers; Bay B has 36 slots for four wheelers.

The JavaFX client communicates over HTTP with a separate Java server on port **8888**. The server
stores data in MySQL. Maven and its wrapper manage the build; JWebServer is included in `local-repo/`.

## Requirements

- **JDK 17 or newer**; JDK 21 is recommended and was used for the test run.
- **MySQL 8**, running locally on port 3306.
- Internet access for the first Maven run. A separate Maven installation is unnecessary.
- A graphical desktop session for the client and server windows.

Run commands from this directory, beside `pom.xml`. Check Java with `java -version`;
set `JAVA_HOME` to your JDK if needed.

## How to run

### 1. Initialize the database

The default connection is `jdbc:mysql://127.0.0.1:3306/db1`, user `root`, with an empty password.
Import the schema using the MySQL client:

**macOS / Linux**

```sh
mysql -u root < db/schema.sql
```

**Windows PowerShell**

```powershell
Get-Content db\schema.sql | mysql -u root
```

Add `-p` to the MySQL command if your database account has a password. The script creates four
tables and seeds the administrator login **`admin` / `admin`**. It does not seed employees or rates.

If your credentials differ, keep them and pass matching settings to the server JVM. For example,
set this in the terminal used to start the server (replace the sample values):

```sh
# macOS / Linux
export JAVA_TOOL_OPTIONS='-Ddb.user=parking -Ddb.password=your_password'
```

```powershell
# Windows PowerShell
$env:JAVA_TOOL_OPTIONS = '-Ddb.user=parking -Ddb.password=your_password'
```

The database user needs access to the `db1` tables. `-Ddb.url=...` can override the JDBC URL.

### 2. Start the server

```sh
./mvnw javafx:run@server
```

Windows: `.\mvnw.cmd javafx:run@server`. Click **start server** in the window and leave it open.
Opening the window alone does not start the HTTP listener.

### 3. Start the client

Open a second terminal in the same directory:

```sh
./mvnw javafx:run@client
```

Windows: `.\mvnw.cmd javafx:run@client`.

Log in as `admin` / `admin`. Add rates for **Two Wheeler** and **Four Wheeler**, then create an
employee with a numeric ID, a 10-digit mobile number, and a JPG, JPEG, or BMP photo. The generated
employee password is printed in the **client terminal**; no real SMS is sent. Use the employee login
to open a bay, select a free slot, and later exit the vehicle using its ticket number.

## Tests

Run the 12 unit tests without a database:

```sh
./mvnw test
```

Run the MySQL integration tests with Docker Desktop or Docker Engine running:

```sh
docker compose -f compose.test.yml up -d --wait
./mvnw -Pintegration verify
docker compose -f compose.test.yml down
```

On Windows, replace `./mvnw` with `.\mvnw.cmd`. The integration profile runs the unit tests,
packages the application, and runs the database tests with Maven Failsafe. It fails if MySQL is
unavailable; tests are never silently skipped. Reports are in `target/surefire-reports/` and
`target/failsafe-reports/`.

The 20 integration tests exercise the public server handlers against an isolated MySQL 8.4
database exposed on `127.0.0.1:3307`. Its data is
disposable. Test defaults are database `parking_test`, user `parking_test`, and password
`parking-test-password`; these are test-only credentials. The tests initialize the real application
schema in that database and reset its tables between cases. They exercise login, password changes,
employee creation, rate management, vehicle entry/exit, daily sales, and SQL injection attempts.

For a separate disposable MySQL instance, set `PARKING_TEST_DB_URL`, `PARKING_TEST_DB_USER`, and
`PARKING_TEST_DB_PASSWORD`. The JDBC URL must select a database named `parking_test`; never point
these settings at application data. Integration tests set their own `db.*` properties and do not
use your application's connection settings.

## CI/CD

GitHub Actions runs on pull requests, pushes to `main`, version tags (`v*`), and manual dispatches.
It compiles and runs unit and real-MySQL integration tests on **JDK 17 and 21**, then uploads the
test reports. Only after both Java builds pass does it produce a source distribution archive.
A `v*` tag also publishes that verified archive as a GitHub Release; publishing uses the workflow's
built-in token. No deployment server or external secrets are required.

The source archive includes the Maven wrapper, schema, and project-local dependency. Unzip it and
follow the run instructions above. This pipeline delivers source releases rather than a native
installer; running the application still requires a JDK, Maven dependency downloads, and MySQL.

## Bugs fixed

- **SQL injection:** every server query and mutation uses a prepared statement; request values are
  bound as data, including names, passwords, vehicle types, and bay names.
- **Leaked database resources:** connections, statements, and result sets are closed after each operation.
- **Incorrect ticket numbers under concurrent entry:** tickets use JDBC-generated keys from their own
  insert instead of reading the largest ID in the table.
- **Duplicate employee IDs:** creation checks the supplied ID and handles duplicate-key rejection.
- **Mobile-number overflow:** 10-digit numbers use `long` rather than `int`.
- **Photo upload paths:** filesystem paths use platform-independent Java APIs.
- **Empty daily sales:** a null sales total is shown as zero.
- **Server lifecycle and navigation:** stopping an unstarted server is guarded, the welcome screen
  continues to login, and the unavailable SMS implementation is replaced by console output.

## Design patterns

- **Strategy:** `ParkingServer` maps each URL to a `RequestHandler` method, keeping request dispatch
  separate from the four feature handler classes.
- **Builder:** `ParkingTicket.Builder` names the ticket fields and adds the generated ticket number
  after the server records the entry.
- **Observer:** `ParkingSubject` notifies the bay screen after a successful vehicle exit so it can
  refresh occupancy without the exit screen depending on a specific bay controller.

## Practical notes

- Photos are stored under `src/content/`, relative to the server's working directory.
- Printing targets `THERMAL Receipt Printer`. A printing failure does not undo a successful entry;
  the error is logged in the client terminal.
- Charges use completed hours with a one-hour minimum: 25 and 119 minutes both cost one hourly
  rate; 125 minutes cost two.
- Passwords remain plain text and HTTP operations do not enforce server-side authorization.
- Logout and employee deletion are not implemented. Closing the exit window without completing an
  exit leaves the bay hidden; reopen it from employee home.

Class diagrams are available in [`docs/uml/`](docs/uml/).
