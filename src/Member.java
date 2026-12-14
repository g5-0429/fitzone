import java.math.BigDecimal;
import java.time.LocalDate;

public class Member {
    public enum Status {
        ACTIVE,
        INACTIVE
    }

    private final long id;
    private final String name;
    private final String phone;
    private final String email;
    private final String plan;
    private final LocalDate startDate;
    private final BigDecimal feesReceived;
    private final LocalDate validUntil;
    private final Status status;

    public Member(long id, String name, String phone, String email, String plan,
                  LocalDate startDate, Status status, BigDecimal feesReceived, LocalDate validUntil) {
        this.id = id;
        this.name = name;
        this.phone = phone;
        this.email = email;
        this.plan = plan;
        this.startDate = startDate;
        this.status = status;
        this.feesReceived = feesReceived;
        this.validUntil = validUntil;
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getPlan() {
        return plan;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public Status getStatus() {
        return status;
    }

    public BigDecimal getFeesReceived() {
        return feesReceived;
    }

    public LocalDate getValidUntil() {
        return validUntil;
    }

    @Override
    public String toString() {
        String feesText = feesReceived != null ? feesReceived.toPlainString() : "0.00";
        return String.format(
                "ID: %d | Name: %s | Phone: %s | Email: %s | Plan: %s | Status: %s "
                        + "| Fees received: %s | Start date: %s | Valid until: %s",
                id, name, phone, email, plan, status, feesText, startDate, validUntil);
    }
}
