package com.bhuvan.loganalyzer.service;

import com.bhuvan.loganalyzer.model.ExceptionGuide;
import java.util.List;
import java.util.Locale;

public final class ExceptionGuideLibrary {
    private ExceptionGuideLibrary() {
    }

    public static ExceptionGuide findGuide(String signature, String summary) {
        String key = (signature + " " + summary).toLowerCase(Locale.ROOT);

        if (key.contains("no stack frame extracted")
                || key.contains("stack trace")
                || key.contains("nullpointerexception occurred")
                || key.matches(".*\\b(exception|error) occurred\\b.*")) {
            return loggingGuide();
        }
        if (key.contains("sqlexception") || key.contains("duplicate entry")) {
            return sqlGuide();
        }
        if (key.contains("nullpointerexception")) {
            return npeGuide();
        }
        if (key.contains("classnotfoundexception")) {
            return classNotFoundGuide();
        }
        if (key.contains("arithmeticexception")) {
            return arithmeticGuide();
        }
        if (key.contains("ioexception")) {
            return ioGuide();
        }
        return null;
    }

    private static ExceptionGuide loggingGuide() {
        return new ExceptionGuide(
                "Missing Stack Trace / Poor Logger Usage",
                "Exceptions are being logged only as plain text messages such as logger.error(\"Error: \" + e.getMessage()) instead of passing the throwable object to the logger. Because of that, the log contains only the message text and loses the stack trace, method flow, and exact source line.",
                "Replace string-only exception logging with structured logger calls that pass the exception object. Also update Log4j pattern layout so every entry shows class, method, line number, and the full throwable stack trace.",
                List.of(
                        "Code logs only e.getMessage() instead of the exception object.",
                        "Catch blocks swallow exceptions and continue execution silently.",
                        "Log4j pattern layout does not include %M, %L, or %throwable.",
                        "Servlet, Service, and DAO layers are inconsistent in how they log and rethrow exceptions."),
                List.of(
                        "Always log with logger.error(\"Context message\", e) for server-side failures.",
                        "Include class, method, line, and throwable pattern fields in Log4j configuration.",
                        "Add contextual details such as request id, input id, or business key, but never log only the message text.",
                        "Catch low-level exceptions close to their layer, log them once with full context, and rethrow meaningful application exceptions."),
                """
                @WebServlet("/food/add")
                public class FoodServlet extends HttpServlet {
                    private static final Logger logger = LogManager.getLogger(FoodServlet.class);
                    private final FoodService foodService = new FoodService();

                    @Override
                    protected void doPost(HttpServletRequest request, HttpServletResponse response)
                            throws ServletException, IOException {
                        try {
                            String foodName = request.getParameter("foodName");
                            double price = Double.parseDouble(request.getParameter("price"));
                            foodService.addFood(foodName, price);
                            response.sendRedirect("success.jsp");
                        } catch (NumberFormatException e) {
                            logger.warn("Invalid numeric input in FoodServlet.doPost", e);
                            request.setAttribute("error", "Invalid numeric input");
                            request.getRequestDispatcher("/add-food.jsp").forward(request, response);
                        } catch (AppException e) {
                            logger.error("Application error in FoodServlet.doPost", e);
                            throw new ServletException("Unable to process request", e);
                        } catch (IOException e) {
                            logger.error("I/O failure in FoodServlet.doPost", e);
                            throw e;
                        }
                    }
                }
                """,
                """
                public class FoodService {
                    private static final Logger logger = LogManager.getLogger(FoodService.class);

                    public void addFood(String foodName, double price) throws AppException {
                        try {
                            if (foodName == null || foodName.trim().isEmpty()) {
                                throw new AppException("Food name is required");
                            }
                            if (price <= 0) {
                                throw new AppException("Price must be greater than zero");
                            }
                            foodDao.insertFood(new Food(foodName.trim(), price));
                        } catch (AppException e) {
                            logger.error("Business or service failure in FoodService.addFood", e);
                            throw e;
                        } catch (NullPointerException e) {
                            logger.error("Unexpected null in FoodService.addFood", e);
                            throw new AppException("Unexpected null while adding food", e);
                        } catch (ArithmeticException e) {
                            logger.error("Arithmetic failure in FoodService.addFood", e);
                            throw new AppException("Arithmetic error in service layer", e);
                        }
                    }
                }
                """,
                """
                public class FoodDao {
                    private static final Logger logger = LogManager.getLogger(FoodDao.class);

                    public void insertFood(Food food) throws AppException {
                        String sql = "INSERT INTO food(food_name, price) VALUES (?, ?)";

                        try (Connection con = DbUtil.getConnection();
                             PreparedStatement ps = con.prepareStatement(sql)) {
                            ps.setString(1, food.getName());
                            ps.setDouble(2, food.getPrice());
                            ps.executeUpdate();
                        } catch (SQLException e) {
                            logger.error("Database error in FoodDao.insertFood", e);
                            throw new AppException("Unable to insert food", e);
                        } catch (ClassNotFoundException e) {
                            logger.error("Driver loading error in FoodDao.insertFood", e);
                            throw new AppException("Database driver unavailable", e);
                        }
                    }
                }
                """,
                """
                // Wrong
                logger.error("Error: " + e.getMessage());

                // Correct
                logger.error("Error occurred while inserting food", e);

                // Log4j2 pattern example
                <?xml version="1.0" encoding="UTF-8"?>
                <Configuration status="WARN">
                  <Appenders>
                    <Console name="Console" target="SYSTEM_OUT">
                      <PatternLayout pattern="%d{yyyy-MM-dd HH:mm:ss} %-5p [%c.%M:%L] - %m%n%throwable"/>
                    </Console>
                    <File name="FileLogger" fileName="logs/app.log" append="true">
                      <PatternLayout pattern="%d{yyyy-MM-dd HH:mm:ss} %-5p [%c.%M:%L] - %m%n%throwable"/>
                    </File>
                  </Appenders>
                  <Loggers>
                    <Root level="info">
                      <AppenderRef ref="Console"/>
                      <AppenderRef ref="FileLogger"/>
                    </Root>
                  </Loggers>
                </Configuration>
                """);
    }

    private static ExceptionGuide sqlGuide() {
        return new ExceptionGuide(
                "SQLException / Duplicate Entry",
                "The DAO is attempting an insert without validating uniqueness at the service boundary, and the error is likely being logged only as a plain message instead of the full throwable.",
                "Validate input in the Servlet, normalize and check business rules in the Service, and keep the DAO responsible for DB access. Also catch SQL duplicate-key errors explicitly and log the full stack trace.",
                List.of(
                        "Food name is unique in the database but insert is called again with the same value.",
                        "Service layer sends raw request data straight to DAO without checking whether the record already exists.",
                        "DAO catches SQLException and logs only e.getMessage(), so class, method, and line number are missing.",
                        "Connection or PreparedStatement handling is inconsistent, causing database failures to be harder to diagnose."),
                List.of(
                        "Keep a unique constraint in the DB and also check existence before insert.",
                        "Log exceptions with the throwable object: logger.error(\"...\", e).",
                        "Map low-level SQLException to a custom service exception instead of exposing SQL details to the Servlet.",
                        "Use try-with-resources in DAO for Connection, PreparedStatement, and ResultSet."),
                """
                @WebServlet("/food/add")
                public class FoodServlet extends HttpServlet {
                    private static final Logger logger = LogManager.getLogger(FoodServlet.class);
                    private final FoodService foodService = new FoodService();

                    @Override
                    protected void doPost(HttpServletRequest request, HttpServletResponse response)
                            throws ServletException, IOException {
                        String foodName = request.getParameter("foodName");
                        String priceParam = request.getParameter("price");

                        try {
                            if (foodName == null || priceParam == null) {
                                throw new AppException("Required request parameters are missing");
                            }

                            double price = Double.parseDouble(priceParam);
                            foodService.addFood(foodName, price);
                            request.setAttribute("success", "Food added successfully");
                            request.getRequestDispatcher("/food-success.jsp").forward(request, response);
                        } catch (NumberFormatException e) {
                            logger.warn("Invalid price received in FoodServlet.doPost", e);
                            request.setAttribute("error", "Invalid price value");
                            request.getRequestDispatcher("/add-food.jsp").forward(request, response);
                        } catch (DuplicateFoodException e) {
                            logger.warn("Duplicate food request in FoodServlet.doPost", e);
                            request.setAttribute("error", e.getMessage());
                            request.getRequestDispatcher("/add-food.jsp").forward(request, response);
                        } catch (AppException e) {
                            logger.error("Application error in FoodServlet.doPost", e);
                            throw new ServletException("Unable to add food", e);
                        }
                    }
                }
                """,
                """
                public class FoodService {
                    private static final Logger logger = LogManager.getLogger(FoodService.class);
                    private final FoodDao foodDao = new FoodDao();

                    public void addFood(String foodName, double price) throws AppException {
                        try {
                            if (foodName == null || foodName.trim().isEmpty()) {
                                throw new AppException("Food name is required");
                            }
                            if (price <= 0) {
                                throw new AppException("Price must be greater than zero");
                            }

                            String normalizedName = foodName.trim();
                            if (foodDao.existsByName(normalizedName)) {
                                throw new DuplicateFoodException("Food already exists: " + normalizedName);
                            }

                            foodDao.insertFood(new Food(normalizedName, price));
                        } catch (DuplicateFoodException e) {
                            logger.warn("Business rule violation in FoodService.addFood", e);
                            throw e;
                        } catch (NullPointerException e) {
                            logger.error("Unexpected null in FoodService.addFood", e);
                            throw new AppException("Unexpected null while adding food", e);
                        } catch (AppException e) {
                            logger.error("Service error in FoodService.addFood", e);
                            throw e;
                        }
                    }
                }
                """,
                """
                public class FoodDao {
                    private static final Logger logger = LogManager.getLogger(FoodDao.class);

                    public boolean existsByName(String foodName) throws AppException {
                        String sql = "SELECT 1 FROM food WHERE food_name = ?";

                        try (Connection con = DbUtil.getConnection();
                             PreparedStatement ps = con.prepareStatement(sql)) {
                            ps.setString(1, foodName);
                            try (ResultSet rs = ps.executeQuery()) {
                                return rs.next();
                            }
                        } catch (SQLException e) {
                            logger.error("SQLException in FoodDao.existsByName", e);
                            throw new AppException("Unable to check existing food", e);
                        }
                    }

                    public void insertFood(Food food) throws AppException {
                        String sql = "INSERT INTO food(food_name, price) VALUES (?, ?)";

                        try (Connection con = DbUtil.getConnection();
                             PreparedStatement ps = con.prepareStatement(sql)) {
                            ps.setString(1, food.getName());
                            ps.setDouble(2, food.getPrice());
                            ps.executeUpdate();
                        } catch (SQLException e) {
                            if (e.getErrorCode() == 1062) {
                                logger.warn("Duplicate entry in FoodDao.insertFood", e);
                                throw new DuplicateFoodException("Food already exists: " + food.getName(), e);
                            }
                            logger.error("SQLException in FoodDao.insertFood", e);
                            throw new AppException("Database error while inserting food", e);
                        }
                    }
                }
                """,
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <Configuration status="WARN">
                  <Appenders>
                    <Console name="Console" target="SYSTEM_OUT">
                      <PatternLayout pattern="%d{yyyy-MM-dd HH:mm:ss} %-5p [%c.%M:%L] - %m%n%throwable"/>
                    </Console>
                  </Appenders>
                  <Loggers>
                    <Root level="info">
                      <AppenderRef ref="Console"/>
                    </Root>
                  </Loggers>
                </Configuration>
                """);
    }

    private static ExceptionGuide npeGuide() {
        return new ExceptionGuide(
                "NullPointerException",
                "Objects from request parameters, session attributes, DAO return values, or dependency initialization are being used without null checks.",
                "Check required request values in the Servlet, validate service inputs, and return explicit errors instead of letting null values flow across layers.",
                List.of(
                        "request.getParameter(...) returned null and the code called trim() or parse on it.",
                        "DAO returned null for a missing record and the Service dereferenced it immediately.",
                        "Connection, logger, or injected dependency was not initialized correctly."),
                List.of(
                        "Fail fast with validation at the Servlet boundary.",
                        "Use explicit null checks before dereferencing objects.",
                        "Return custom exceptions or Optional-style handling instead of unexpected nulls."),
                """
                if (request.getParameter("foodName") == null) {
                    throw new AppException("foodName parameter is missing");
                }
                """,
                """
                if (food == null) {
                    throw new AppException("Food object cannot be null");
                }
                """,
                """
                Food food = findById(id);
                if (food == null) {
                    throw new AppException("Food not found for id=" + id);
                }
                """,
                """
                logger.error("NullPointerException in {}.{}",
                    getClass().getSimpleName(), "methodName", e);
                """);
    }

    private static ExceptionGuide classNotFoundGuide() {
        return new ExceptionGuide(
                "ClassNotFoundException",
                "The JDBC driver or required application class is missing from Tomcat or WEB-INF/lib, or the configured class name is wrong.",
                "Add the correct dependency JAR, verify the driver class name, and fail application startup early instead of discovering it only during a request.",
                List.of(
                        "MySQL JDBC driver jar is missing from WEB-INF/lib or Tomcat lib.",
                        "Incorrect driver class such as using the old MySQL driver name.",
                        "Refactored package/class names but deployment still points to the old class."),
                List.of(
                        "Keep JDBC driver jars in WEB-INF/lib or Tomcat lib consistently.",
                        "Load the driver once in a DB utility or startup initializer.",
                        "Log startup failures clearly and stop invalid deployment early."),
                """
                throw new ServletException("Required application class is missing", e);
                """,
                """
                // service usually wraps configuration/startup exceptions
                throw new AppException("Required dependency is not available", e);
                """,
                """
                static {
                    try {
                        Class.forName("com.mysql.cj.jdbc.Driver");
                    } catch (ClassNotFoundException e) {
                        throw new RuntimeException("MySQL JDBC driver not found", e);
                    }
                }
                """,
                """
                logger.error("Missing class or driver during startup", e);
                """);
    }

    private static ExceptionGuide arithmeticGuide() {
        return new ExceptionGuide(
                "ArithmeticException",
                "Business logic in the service layer is performing an invalid calculation such as division by zero.",
                "Validate calculation inputs before performing arithmetic and convert technical failures into meaningful service exceptions.",
                List.of(
                        "Dividing by zero in price, quantity, discount, or rating calculations.",
                        "Bad assumptions about counts or totals always being non-zero."),
                List.of(
                        "Guard divisors before calculating.",
                        "Keep arithmetic logic in the service layer, not in the Servlet.",
                        "Log invalid state with full context and fail with a clear message."),
                """
                // Servlet should only parse and validate input
                int quantity = Integer.parseInt(request.getParameter("quantity"));
                """,
                """
                if (quantity == 0) {
                    throw new AppException("Quantity cannot be zero");
                }
                double avg = total / quantity;
                """,
                """
                // DAO normally should not perform business math; keep calculations above the DAO.
                """,
                """
                logger.error("ArithmeticException during service calculation", e);
                """);
    }

    private static ExceptionGuide ioGuide() {
        return new ExceptionGuide(
                "IOException",
                "The Servlet layer is reading request bodies, files, or response streams unsafely, or the client disconnected during output.",
                "Handle IO close to the Servlet boundary, log the full exception, and rethrow or return a safe error response as appropriate.",
                List.of(
                        "Reading uploaded files or request streams failed.",
                        "Writing the response failed because the client disconnected.",
                        "External file or network resource access failed."),
                List.of(
                        "Use try-with-resources for streams.",
                        "Catch IOException in the Servlet layer where request/response IO happens.",
                        "Log full stack traces and context such as file name or endpoint."),
                """
                try {
                    request.getRequestDispatcher("/result.jsp").forward(request, response);
                } catch (IOException e) {
                    logger.error("IOException in FoodServlet.doPost", e);
                    throw e;
                }
                """,
                """
                // Service can wrap upstream file/network IO if business logic depends on it
                throw new AppException("Unable to process uploaded content", e);
                """,
                """
                try (InputStream input = part.getInputStream()) {
                    // read file safely
                } catch (IOException e) {
                    logger.error("IOException while reading upload", e);
                    throw new AppException("Unable to read uploaded file", e);
                }
                """,
                """
                logger.error("IOException while processing servlet request", e);
                """);
    }
}
