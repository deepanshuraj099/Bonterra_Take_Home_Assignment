package com.communitybridge.seed;

import com.communitybridge.domain.Money;
import com.communitybridge.security.Role;
import com.communitybridge.seed.WorkbookReader.RawWorkbook;
import com.communitybridge.seed.WorkbookReader.SheetRow;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Checks every workbook rule and reports all problems together, so one run shows everything to fix. */
@Component
@Profile("setup")
public class SeedValidator {

    private static final Pattern ID = Pattern.compile("^[A-Za-z0-9_-]{1,32}$");
    private static final int MAX_NAME = 120;

    /**
     * Returns clean data, or throws with the complete list of problems.
     *
     * @throws SeedException when anything is wrong
     */
    public SeedData validate(RawWorkbook workbook) {
        List<String> errors = new ArrayList<>(workbook.errors());

        List<SeedData.Organization> organizations = new ArrayList<>();
        Set<String> organizationIds = new HashSet<>();
        Set<String> organizationNames = new HashSet<>();
        for (SheetRow row : workbook.sheets().get("Organizations")) {
            String id = uniqueId(row, "Organizations", "organization_id", organizationIds, errors);
            String name = name(row, "Organizations", "organization_name", errors);
            if (name != null && !organizationNames.add(name)) {
                errors.add(place("Organizations", row, "organization_name") + "duplicate name " + name);
            }
            organizations.add(new SeedData.Organization(id, name));
        }

        List<SeedData.StaffRow> staff = new ArrayList<>();
        Set<String> staffIds = new HashSet<>();
        for (SheetRow row : workbook.sheets().get("Staff")) {
            String role = row.get("role");
            if (role != null && !isRole(role)) {
                errors.add(place("Staff", row, "role") + "unknown role " + role);
            }
            staff.add(new SeedData.StaffRow(uniqueId(row, "Staff", "staff_id", staffIds, errors),
                    knownOrganization(row, "Staff", organizationIds, errors), name(row, "Staff", "staff_name", errors), role));
        }

        List<SeedData.ParticipantRow> participants = new ArrayList<>();
        Set<String> participantIds = new HashSet<>();
        for (SheetRow row : workbook.sheets().get("Participants")) {
            participants.add(new SeedData.ParticipantRow(
                    uniqueId(row, "Participants", "participant_id", participantIds, errors),
                    knownOrganization(row, "Participants", organizationIds, errors),
                    name(row, "Participants", "participant_name", errors)));
        }

        List<SeedData.FundRow> funds = new ArrayList<>();
        Set<String> fundIds = new HashSet<>();
        Set<List<String>> fundNames = new HashSet<>();
        for (SheetRow row : workbook.sheets().get("Funds")) {
            funds.add(fund(row, fundIds, fundNames, organizationIds, errors));
        }

        requireCompleteOrganizations(organizationIds, staff, participants, funds, errors);
        if (!errors.isEmpty()) {
            throw new SeedException(errors);
        }
        return new SeedData(organizations, staff, participants, funds);
    }

    private static SeedData.FundRow fund(SheetRow row, Set<String> ids, Set<List<String>> names,
            Set<String> organizationIds, List<String> errors) {
        String id = uniqueId(row, "Funds", "fund_id", ids, errors);
        String organization = knownOrganization(row, "Funds", organizationIds, errors);
        String name = name(row, "Funds", "fund_name", errors);
        if (organization != null && name != null && !names.add(List.of(organization, name))) {
            errors.add(place("Funds", row, "fund_name") + "duplicate name in this organization");
        }
        BigDecimal allocated = money(row, "allocated_amount", errors);
        BigDecimal committed = money(row, "opening_committed_amount", errors);
        BigDecimal paid = money(row, "opening_paid_amount", errors);
        if (allocated != null && allocated.signum() == 0) {
            errors.add(place("Funds", row, "allocated_amount") + "must be greater than 0");
        }
        if (committed != null && committed.signum() != 0) {
            errors.add(place("Funds", row, "opening_committed_amount") + "must be 0.00: no request exists to pay it out");
        }
        if (allocated != null && paid != null && paid.compareTo(allocated) > 0) {
            errors.add(place("Funds", row, "opening_paid_amount") + "is more than allocated_amount");
        }
        return new SeedData.FundRow(id, organization, name, allocated, paid);
    }

    private static void requireCompleteOrganizations(Set<String> organizationIds, List<SeedData.StaffRow> staff,
            List<SeedData.ParticipantRow> participants, List<SeedData.FundRow> funds, List<String> errors) {
        if (organizationIds.isEmpty()) {
            errors.add("Organizations: at least one organization is required");
        }
        for (String id : organizationIds) {
            for (Role role : Role.values()) {
                if (staff.stream().noneMatch(s -> id.equals(s.organizationId()) && role.name().equals(s.role()))) {
                    errors.add("Staff: organization " + id + " has no " + role);
                }
            }
            if (participants.stream().noneMatch(p -> id.equals(p.organizationId()))) {
                errors.add("Participants: organization " + id + " has no participant");
            }
            if (funds.stream().noneMatch(f -> id.equals(f.organizationId()))) {
                errors.add("Funds: organization " + id + " has no fund");
            }
        }
    }

    private static String uniqueId(SheetRow row, String sheet, String column, Set<String> seen, List<String> errors) {
        String id = row.get(column);
        if (id == null) {
            return null;
        }
        if (!ID.matcher(id).matches()) {
            errors.add(place(sheet, row, column) + "must be 1 to 32 letters, digits, underscore or hyphen");
        } else if (!seen.add(id)) {
            errors.add(place(sheet, row, column) + "duplicate ID " + id);
        }
        return id;
    }

    private static String knownOrganization(SheetRow row, String sheet, Set<String> organizationIds, List<String> errors) {
        String id = row.get("organization_id");
        if (id != null && !organizationIds.contains(id)) {
            errors.add(place(sheet, row, "organization_id") + "unknown organization " + id);
        }
        return id;
    }

    private static String name(SheetRow row, String sheet, String column, List<String> errors) {
        String name = row.get(column);
        if (name != null && name.length() > MAX_NAME) {
            errors.add(place(sheet, row, column) + "must be at most " + MAX_NAME + " characters");
        }
        return name;
    }

    private static BigDecimal money(SheetRow row, String column, List<String> errors) {
        String text = row.get(column);
        if (text == null) {
            return null;
        }
        BigDecimal amount = Money.parseOrNull(text);
        if (amount == null) {
            errors.add(place("Funds", row, column) + "must be an amount such as 300.00");
        }
        return amount;
    }

    private static boolean isRole(String text) {
        for (Role role : Role.values()) {
            if (role.name().equals(text)) {
                return true;
            }
        }
        return false;
    }

    private static String place(String sheet, SheetRow row, String column) {
        return sheet + "!" + row.number() + " " + column + ": ";
    }
}
