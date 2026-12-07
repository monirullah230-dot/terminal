package com.expensetracker;

import com.expensetracker.model.MonthlySummary;
import com.expensetracker.model.Person;
import com.expensetracker.model.Role;
import com.expensetracker.model.Transaction;
import com.expensetracker.model.TransactionType;
import com.expensetracker.service.AuthService;
import com.expensetracker.service.ReportService;
import com.expensetracker.service.TransactionService;

import java.time.LocalDate;
import java.util.List;
import java.util.Scanner;

/** Terminal (console) version of the Expense Tracker. Uses the same services and data/ files as the GUI. */
public class ConsoleMain {
    private static final String CURRENCY = "Tk ";
    private static final Scanner in = new Scanner(System.in);

    private final AuthService auth = new AuthService();
    private final TransactionService tx = new TransactionService();
    private final ReportService report = new ReportService(tx);

    public static void main(String[] args) {
        new ConsoleMain().run();
    }

    // ---------- helpers ----------
    private static String ask(String label) {
        System.out.print(label);
        return in.hasNextLine() ? in.nextLine().trim() : "";
    }

    private static String askPassword(String label) {
        java.io.Console c = System.console();
        if (c != null) {
            char[] pw = c.readPassword(label);
            return pw == null ? "" : new String(pw);
        }
        return ask(label);
    }

    private static int askChoice(String label, int min, int max) {
        while (true) {
            String s = ask(label);
            try {
                int n = Integer.parseInt(s);
                if (n >= min && n <= max) return n;
            } catch (NumberFormatException ignored) { }
            System.out.println("  Please enter a number from " + min + " to " + max + ".");
        }
    }

    private static double askAmount(String label) {
        while (true) {
            try {
                double v = Double.parseDouble(ask(label).replace(",", ""));
                if (v > 0) return v;
            } catch (NumberFormatException ignored) { }
            System.out.println("  Enter a positive number.");
        }
    }

    private static LocalDate askDate(String label) {
        while (true) {
            String s = ask(label + " (YYYY-MM-DD, Enter = today): ");
            if (s.isEmpty()) return LocalDate.now();
            try {
                return LocalDate.parse(s);
            } catch (Exception e) {
                System.out.println("  Wrong format. Example: 2026-12-07");
            }
        }
    }

    private static String money(double v) { return String.format("%s%,.2f", CURRENCY, v); }

    private static void line() { System.out.println("-".repeat(78)); }

    private static void title(String t) {
        System.out.println();
        System.out.println("=".repeat(78));
        System.out.println("  " + t);
        System.out.println("=".repeat(78));
    }

    // ---------- main loop ----------
    private void run() {
        while (true) {
            title("PERSONAL EXPENSE TRACKER");
            System.out.println("  1. Log in as User");
            System.out.println("  2. Log in as Owner");
            System.out.println("  3. Create an account");
            System.out.println("  4. Forgot password");
            System.out.println("  0. Exit");
            int c = askChoice("Choose: ", 0, 4);
            try {
                switch (c) {
                    case 1 -> login(Role.USER);
                    case 2 -> login(Role.OWNER);
                    case 3 -> register();
                    case 4 -> forgot();
                    case 0 -> { System.out.println("Goodbye!"); return; }
                }
            } catch (IllegalArgumentException e) {
                System.out.println("  ! " + e.getMessage());
            }
        }
    }

    // ---------- auth screens ----------
    private void login(Role role) {
        String u = ask("Username: ");
        String p = askPassword("Password: ");
        Person me = auth.login(u, p, role);
        System.out.println("  Welcome, " + me.getUsername() + "!  (" + me.describe() + ")");
        if (role == Role.OWNER) ownerMenu(me); else userMenu(me);
        auth.logout();
    }

    private void register() {
        String u = ask("Choose a username: ");
        String p = askPassword("Password (6+ chars, upper, lower, number): ");
        String c = askPassword("Confirm password: ");
        List<String> qs = AuthService.QUESTIONS;
        for (int i = 0; i < qs.size(); i++) System.out.println("  " + (i + 1) + ". " + qs.get(i));
        String q = qs.get(askChoice("Security question: ", 1, qs.size()) - 1);
        String a = ask("Answer: ");
        auth.register(u, p, c, q, a);
        System.out.println("  Account created. You can log in now.");
    }

    private void forgot() {
        String u = ask("Username: ");
        System.out.println("  Question: " + auth.getSecurityQuestion(u));
        String a = ask("Your answer: ");
        String p = askPassword("New password: ");
        String c = askPassword("Confirm new password: ");
        auth.resetPassword(u, a, p, c);
        System.out.println("  Password changed. You can log in now.");
    }

    // ---------- user menu ----------
    private void userMenu(Person me) {
        String u = me.getUsername();
        while (true) {
            title("DASHBOARD - " + u);
            System.out.println("  Income " + money(tx.total(u, TransactionType.INCOME))
                    + "   Expenses " + money(tx.total(u, TransactionType.EXPENSE))
                    + "   Balance " + money(tx.balance(u)));
            line();
            System.out.println("  1. Add income");
            System.out.println("  2. Add expense");
            System.out.println("  3. View all transactions");
            System.out.println("  4. Edit a transaction");
            System.out.println("  5. Delete a transaction");
            System.out.println("  6. Monthly summary");
            System.out.println("  7. Expenses by category");
            System.out.println("  8. Export report to file");
            System.out.println("  0. Log out");
            int c = askChoice("Choose: ", 0, 8);
            try {
                switch (c) {
                    case 1 -> add(u, TransactionType.INCOME);
                    case 2 -> add(u, TransactionType.EXPENSE);
                    case 3 -> printTransactions(tx.getFor(u));
                    case 4 -> edit(u);
                    case 5 -> delete(u);
                    case 6 -> printMonthly(u);
                    case 7 -> printCategories(u);
                    case 8 -> System.out.println("  Saved: " + report.export(u).toAbsolutePath());
                    case 0 -> { return; }
                }
            } catch (RuntimeException e) {
                System.out.println("  ! " + e.getMessage());
            }
        }
    }

    private String askCategory(TransactionType type) {
        List<String> cats = type == TransactionType.INCOME
                ? TransactionService.INCOME_CATEGORIES : TransactionService.EXPENSE_CATEGORIES;
        for (int i = 0; i < cats.size(); i++) System.out.println("  " + (i + 1) + ". " + cats.get(i));
        return cats.get(askChoice("Category: ", 1, cats.size()) - 1);
    }

    private void add(String u, TransactionType type) {
        String cat = askCategory(type);
        double amt = askAmount("Amount: ");
        LocalDate d = askDate("Date");
        String note = ask("Note (optional): ");
        tx.add(Transaction.create(type, Transaction.newId(), u, cat, amt, d, note));
        System.out.println("  " + type.getLabel() + " saved.");
    }

    private void printTransactions(List<Transaction> list) {
        if (list.isEmpty()) { System.out.println("  No transactions yet."); return; }
        line();
        System.out.printf("%-9s %-11s %-8s %-14s %14s  %s%n", "ID", "Date", "Type", "Category", "Amount", "Note");
        line();
        for (Transaction t : list) {
            System.out.printf("%-9s %-11s %-8s %-14s %,14.2f  %s%n", t.getId(), t.getDate(),
                    t.getType().getLabel(), t.getCategory(), t.getAmount(), t.getDescription());
        }
        line();
    }

    private Transaction findOwn(String u, String id) {
        return tx.getFor(u).stream().filter(t -> t.getId().equalsIgnoreCase(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No transaction with that ID."));
    }

    private void edit(String u) {
        printTransactions(tx.getFor(u));
        if (tx.getFor(u).isEmpty()) return;
        Transaction t = findOwn(u, ask("ID to edit: "));
        System.out.println("  Press Enter to keep the current value.");
        String cat = askCategoryKeep(t);
        String a = ask("Amount [" + t.getAmount() + "]: ");
        String d = ask("Date [" + t.getDate() + "]: ");
        String n = ask("Note [" + t.getDescription() + "]: ");
        double amount = a.isEmpty() ? t.getAmount() : Double.parseDouble(a.replace(",", ""));
        if (amount <= 0) throw new IllegalArgumentException("Amount must be positive.");
        LocalDate date = d.isEmpty() ? t.getDate() : LocalDate.parse(d);
        tx.update(t.getId(), cat, amount, date, n.isEmpty() ? t.getDescription() : n);
        System.out.println("  Updated.");
    }

    private String askCategoryKeep(Transaction t) {
        List<String> cats = t.getType() == TransactionType.INCOME
                ? TransactionService.INCOME_CATEGORIES : TransactionService.EXPENSE_CATEGORIES;
        for (int i = 0; i < cats.size(); i++) System.out.println("  " + (i + 1) + ". " + cats.get(i));
        String s = ask("Category number [" + t.getCategory() + "]: ");
        if (s.isEmpty()) return t.getCategory();
        int n = Integer.parseInt(s);
        if (n < 1 || n > cats.size()) throw new IllegalArgumentException("Invalid category.");
        return cats.get(n - 1);
    }

    private void delete(String u) {
        printTransactions(tx.getFor(u));
        if (tx.getFor(u).isEmpty()) return;
        Transaction t = findOwn(u, ask("ID to delete: "));
        if (ask("Delete " + t.getCategory() + " " + money(t.getAmount()) + "? (y/n): ").equalsIgnoreCase("y")) {
            tx.delete(t.getId());
            System.out.println("  Deleted.");
        }
    }

    private void printMonthly(String u) {
        List<MonthlySummary> list = tx.monthlySummary(u);
        if (list.isEmpty()) { System.out.println("  No data yet."); return; }
        line();
        System.out.printf("%-10s %16s %16s %16s%n", "Month", "Income", "Expenses", "Balance");
        line();
        for (MonthlySummary m : list)
            System.out.printf("%-10s %,16.2f %,16.2f %,16.2f%n", m.month(), m.income(), m.expense(), m.balance());
        line();
    }

    private void printCategories(String u) {
        var map = tx.expenseByCategory(u);
        if (map.isEmpty()) { System.out.println("  No expenses yet."); return; }
        double total = map.values().stream().mapToDouble(Double::doubleValue).sum();
        line();
        map.forEach((cat, amt) -> {
            int bars = (int) Math.round(amt / total * 30);
            System.out.printf("%-15s %,14.2f  %5.1f%%  %s%n", cat, amt, amt / total * 100, "#".repeat(bars));
        });
        line();
    }

    // ---------- owner menu ----------
    private void ownerMenu(Person me) {
        while (true) {
            title("OWNER DASHBOARD");
            System.out.println("  1. List all users with totals");
            System.out.println("  2. View a user's transactions");
            System.out.println("  3. View a user's report");
            System.out.println("  4. Delete a user");
            System.out.println("  0. Log out");
            int c = askChoice("Choose: ", 0, 4);
            try {
                switch (c) {
                    case 1 -> listUsers();
                    case 2 -> printTransactions(tx.getFor(pickUser()));
                    case 3 -> System.out.println(report.generate(pickUser()));
                    case 4 -> deleteUser();
                    case 0 -> { return; }
                }
            } catch (RuntimeException e) {
                System.out.println("  ! " + e.getMessage());
            }
        }
    }

    private void listUsers() {
        List<Person> users = auth.getUsers();
        if (users.isEmpty()) { System.out.println("  No users registered yet."); return; }
        line();
        System.out.printf("%-20s %14s %14s %14s %6s%n", "Username", "Income", "Expenses", "Balance", "Rows");
        line();
        for (Person p : users) {
            String n = p.getUsername();
            double i = tx.total(n, TransactionType.INCOME), e = tx.total(n, TransactionType.EXPENSE);
            System.out.printf("%-20s %,14.2f %,14.2f %,14.2f %6d%n", n, i, e, i - e, tx.getFor(n).size());
        }
        line();
    }

    private String pickUser() {
        String name = ask("Username: ");
        return auth.getUsers().stream().map(Person::getUsername)
                .filter(n -> n.equalsIgnoreCase(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No such user."));
    }

    private void deleteUser() {
        String name = pickUser();
        if (ask("Delete '" + name + "' and all their records? (y/n): ").equalsIgnoreCase("y")) {
            auth.deleteUser(name);
            tx.deleteAllFor(name);
            System.out.println("  User deleted.");
        }
    }
}
