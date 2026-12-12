package jp.m.multi.dto.auth;

import java.io.Serializable;

public final class LoginUserDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private final long accountId;
    private final long profileId;
    private final AccountType accountType;
    private final String displayName;
    private final String schoolEmail;
    private final long profileImageId;
    private final String profileImagePath;

    public LoginUserDto(long accountId, long profileId, AccountType accountType, String displayName,
            String schoolEmail, long profileImageId, String profileImagePath) {
        this.accountId = accountId;
        this.profileId = profileId;
        this.accountType = accountType;
        this.displayName = displayName;
        this.schoolEmail = schoolEmail;
        this.profileImageId = profileImageId;
        this.profileImagePath = profileImagePath;
    }

    public long getAccountId() {
        return accountId;
    }

    public long getProfileId() {
        return profileId;
    }

    public AccountType getAccountType() {
        return accountType;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getSchoolEmail() {
        return schoolEmail;
    }

    public long getProfileImageId() {
        return profileImageId;
    }

    public String getProfileImagePath() {
        return profileImagePath;
    }

}
