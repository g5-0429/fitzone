import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Scanner;

public class App {
    private static final String[] PLANS = {"Basic", "Standard", "Premium"};

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in)) {
            MemberDao dao = connect(scanner);
            System.out.println("Connected to " + dao.getDatabaseName() + ".");
            runMenu(dao, scanner);
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
            System.exit(1);
        } catch (NoSuchElementException e) {
            System.out.println("\nGoodbye.");
        }
    }

    private static MemberDao connect(Scanner scanner) throws SQLException {
        String user = System.getenv("MYSQL_USER");
        if (user == null || user.trim().isEmpty()) {
            user = readText(scanner, "MySQL username: ", 128);
        }
        String password = System.getenv("MYSQL_PASSWORD");
        if (password == null) {
            System.out.print("MySQL password (blank if none): ");
            password = scanner.nextLine();
        }
        MemberDao dao = new MemberDao(System.getenv("MYSQL_URL"), user, password);
        dao.initializeSchema();
        return dao;
    }

    private static void runMenu(MemberDao dao, Scanner scanner) {
        while (true) {
            System.out.println("\n=== Member Manager ===");
            System.out.println("1. Add member");
            System.out.println("2. View all members");
            System.out.println("3. Find member by ID");
            System.out.println("4. Search members");
            System.out.println("5. Update status");
            System.out.println("6. Remove member");
            System.out.println("0. Exit");

            int choice = readInt(scanner, "Choose: ", 0, 6);
            if (choice == 0) {
                System.out.println("Goodbye.");
                return;
            }
            try {
                if (choice == 1) addMember(scanner, dao);
                else if (choice == 2) viewMembers(dao);
                else if (choice == 3) findMember(scanner, dao);
                else if (choice == 4) searchMembers(scanner, dao);
                else if (choice == 5) updateStatus(scanner, dao);
                else if (choice == 6) removeMember(scanner, dao);
            } catch (SQLException e) {
                System.err.println("Database error: " + e.getMessage());
            }
        }
    }

    private static void addMember(Scanner scanner, MemberDao dao) throws SQLException {
        String name = readText(scanner, "Name: ", MemberDao.MAX_NAME_LENGTH);
        String phone = readPhone(scanner);
        String email = readEmail(scanner);
        String plan = choosePlan(scanner);
        Member.Status status = chooseStatus(scanner);
        BigDecimal fees = readFees(scanner);
        LocalDate start = LocalDate.now();
        LocalDate validUntil = readValidUntil(scanner, start);

        long id = dao.addMember(name, phone, email, plan, start, status, fees, validUntil);
        System.out.println("Member added with ID " + id + ".");
    }

    private static void viewMembers(MemberDao dao) throws SQLException {
        List<Member> members = dao.findAll();
        if (members.isEmpty()) {
            System.out.println("No members found.");
            return;
        }
        members.forEach(System.out::println);
    }

    private static void findMember(Scanner scanner, MemberDao dao) throws SQLException {
        long id = readId(scanner);
        Optional<Member> member = dao.findById(id);
        System.out.println(member.map(Object::toString).orElse("No member found with ID " + id + "."));
    }

    private static void searchMembers(Scanner scanner, MemberDao dao) throws SQLException {
        String query = readText(scanner, "Search (name/phone/email): ", MemberDao.MAX_EMAIL_LENGTH);
        List<Member> matches = dao.search(query);
        if (matches.isEmpty()) {
            System.out.println("No members matched \"" + query + "\".");
            return;
        }
        matches.forEach(System.out::println);
    }

    private static void updateStatus(Scanner scanner, MemberDao dao) throws SQLException {
        long id = readId(scanner);
        Optional<Member> existing = dao.findById(id);
        if (!existing.isPresent()) {
            System.out.println("No member found with ID " + id + ".");
            return;
        }
        System.out.println("Current: " + existing.get());
        Member.Status status = chooseStatus(scanner);
        System.out.println(dao.updateStatus(id, status) ? "Status updated." : "Member not found.");
    }

    private static void removeMember(Scanner scanner, MemberDao dao) throws SQLException {
        long id = readId(scanner);
        System.out.println(dao.removeMember(id) ? "Member " + id + " removed." : "No member found with ID " + id + ".");
    }

    private static String choosePlan(Scanner scanner) {
        System.out.println("Plan: 1. Basic  2. Standard  3. Premium");
        return PLANS[readInt(scanner, "Choose (1-3): ", 1, PLANS.length) - 1];
    }

    private static Member.Status chooseStatus(Scanner scanner) {
        System.out.println("Status: 1. Active  2. Inactive");
        return readInt(scanner, "Choose (1-2): ", 1, 2) == 1 ? Member.Status.ACTIVE : Member.Status.INACTIVE;
    }

    private static String readText(Scanner scanner, String prompt, int maxLen) {
        while (true) {
            System.out.print(prompt);
            String value = scanner.nextLine().trim();
            if (!value.isEmpty() && value.length() <= maxLen) {
                return value;
            }
            System.out.println("Enter 1 to " + maxLen + " characters.");
        }
    }

    private static String readPhone(Scanner scanner) {
        while (true) {
            String phone = readText(scanner, "Phone: ", MemberDao.MAX_PHONE_LENGTH);
            if (isValidPhone(phone)) return phone;
            System.out.println("Enter a valid phone number (at least 7 digits).");
        }
    }

    private static String readEmail(Scanner scanner) {
        while (true) {
            String email = readText(scanner, "Email: ", MemberDao.MAX_EMAIL_LENGTH);
            if (isValidEmail(email)) return email;
            System.out.println("Enter a valid email (e.g. name@example.com).");
        }
    }

    private static BigDecimal readFees(Scanner scanner) {
        while (true) {
            System.out.print("Fees received: ");
            Optional<BigDecimal> fees = parseFees(scanner.nextLine());
            if (fees.isPresent()) return fees.get();
            System.out.println("Enter a non-negative amount with up to 2 decimal places.");
        }
    }

    private static LocalDate readValidUntil(Scanner scanner, LocalDate start) {
        while (true) {
            System.out.print("Valid until (YYYY-MM-DD): ");
            Optional<LocalDate> date = parseValidUntil(scanner.nextLine(), start);
            if (date.isPresent()) return date.get();
            System.out.println("Enter a valid date on or after " + start + ".");
        }
    }

    private static int readInt(Scanner scanner, String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            try {
                int val = Integer.parseInt(scanner.nextLine().trim());
                if (val >= min && val <= max) return val;
            } catch (NumberFormatException ignored) {}
            System.out.println("Enter a number from " + min + " to " + max + ".");
        }
    }

    private static long readId(Scanner scanner) {
        while (true) {
            System.out.print("Member ID: ");
            try {
                long id = Long.parseLong(scanner.nextLine().trim());
                if (id > 0) return id;
            } catch (NumberFormatException ignored) {}
            System.out.println("Enter a positive member ID.");
        }
    }

    static boolean isValidPhone(String phone) {
        if (phone == null || phone.length() > MemberDao.MAX_PHONE_LENGTH || !phone.matches("^[+0-9()\\s-]+$")) {
            return false;
        }
        return phone.chars().filter(Character::isDigit).count() >= 7;
    }

    static boolean isValidEmail(String email) {
        return email != null && email.length() <= MemberDao.MAX_EMAIL_LENGTH
                && email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    }

    static Optional<BigDecimal> parseFees(String input) {
        if (input == null || input.trim().isEmpty()) return Optional.empty();
        try {
            BigDecimal fees = new BigDecimal(input.trim()).setScale(2, RoundingMode.UNNECESSARY);
            return fees.signum() >= 0 && fees.precision() <= 15 ? Optional.of(fees) : Optional.empty();
        } catch (NumberFormatException | ArithmeticException e) {
            return Optional.empty();
        }
    }

    static Optional<LocalDate> parseValidUntil(String input, LocalDate start) {
        if (input == null || input.trim().isEmpty()) return Optional.empty();
        try {
            LocalDate date = LocalDate.parse(input.trim());
            return date.isBefore(start) ? Optional.empty() : Optional.of(date);
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
