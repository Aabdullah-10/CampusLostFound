package com.campuslostfound.backend.database

import java.sql.Connection
import org.mindrot.jbcrypt.BCrypt


object DatabaseSchema {
    fun init(connectionProvider: () -> Connection) {
        connectionProvider().use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'Users' AND schema_id = SCHEMA_ID('dbo'))
                    BEGIN
                        CREATE TABLE dbo.Users (
                            UserId BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
                            FullName NVARCHAR(100) NOT NULL,
                            Email NVARCHAR(255) NOT NULL,
                            PhoneNumber NVARCHAR(20) NOT NULL,
                            PasswordHash NVARCHAR(255) NOT NULL,
                            Role NVARCHAR(20) NOT NULL CONSTRAINT DF_Users_Role DEFAULT N'student',
                            CreatedAt DATETIME2(3) NOT NULL CONSTRAINT DF_Users_CreatedAt DEFAULT SYSUTCDATETIME()
                        );
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UQ_Users_Email' AND object_id = OBJECT_ID('dbo.Users'))
                    BEGIN
                        CREATE UNIQUE INDEX UQ_Users_Email ON dbo.Users(Email);
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UQ_Users_PhoneNumber' AND object_id = OBJECT_ID('dbo.Users'))
                    BEGIN
                        CREATE UNIQUE INDEX UQ_Users_PhoneNumber ON dbo.Users(PhoneNumber);
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.Users', 'Role') IS NULL
                    BEGIN
                        ALTER TABLE dbo.Users ADD Role NVARCHAR(20) NOT NULL CONSTRAINT DF_Users_Role DEFAULT N'student' WITH VALUES;
                    END
                    """.trimIndent()
                )

                val adminPasswordHash = BCrypt.hashpw("Admin@123", BCrypt.gensalt())
                connection.prepareStatement(
                    """
                    IF NOT EXISTS (SELECT 1 FROM dbo.Users WHERE Email = ?)
                       AND NOT EXISTS (SELECT 1 FROM dbo.Users WHERE PhoneNumber = ?)
                    BEGIN
                        INSERT INTO dbo.Users (FullName, Email, PhoneNumber, PasswordHash, Role)
                        VALUES (N'مدير النظام', ?, ?, ?, N'admin');
                    END
                    """.trimIndent()
                ).use { insertAdmin ->
                    insertAdmin.setString(1, "admin@campuslostfound.local")
                    insertAdmin.setString(2, "01000000000")
                    insertAdmin.setString(3, "admin@campuslostfound.local")
                    insertAdmin.setString(4, "01000000000")
                    insertAdmin.setString(5, adminPasswordHash)
                    insertAdmin.executeUpdate()
                }

                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'LostItems' AND schema_id = SCHEMA_ID('dbo'))
                    BEGIN
                        CREATE TABLE dbo.LostItems (
                            LostItemId BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
                            UserId BIGINT NOT NULL,
                            Title NVARCHAR(150) NOT NULL,
                            Description NVARCHAR(1000) NULL,
                            Category NVARCHAR(100) NULL,
                            Location NVARCHAR(200) NULL,
                            LostDate DATETIME2(3) NULL,
                            ContactInfo NVARCHAR(300) NULL,
                            ImageUrl NVARCHAR(300) NULL,
                            FinderName NVARCHAR(80) NULL,
                            Phone NVARCHAR(20) NULL,
                            ShowPhone BIT NOT NULL CONSTRAINT DF_LostItems_ShowPhone DEFAULT 0,
                            Status NVARCHAR(30) NOT NULL CONSTRAINT DF_LostItems_Status DEFAULT N'OPEN',
                            ReviewStatus NVARCHAR(20) NOT NULL CONSTRAINT DF_LostItems_ReviewStatus DEFAULT N'pending',
                            RejectReason NVARCHAR(500) NULL,
                            DeliveredAt DATETIME2(3) NULL,
                            DeliveredByAdminId BIGINT NULL,
                            DeliveryClaimantName NVARCHAR(120) NULL,
                            DeliveryClaimantId NVARCHAR(100) NULL,
                            DeliveryNote NVARCHAR(500) NULL,
                            CreatedAt DATETIME2(3) NOT NULL CONSTRAINT DF_LostItems_CreatedAt DEFAULT SYSUTCDATETIME(),
                            CONSTRAINT FK_LostItems_Users FOREIGN KEY (UserId) REFERENCES dbo.Users(UserId)
                        );
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.LostItems', 'Category') IS NULL
                    BEGIN
                        ALTER TABLE dbo.LostItems ADD Category NVARCHAR(100) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.LostItems', 'ContactInfo') IS NULL
                    BEGIN
                        ALTER TABLE dbo.LostItems ADD ContactInfo NVARCHAR(300) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.LostItems', 'ImageUrl') IS NULL
                    BEGIN
                        ALTER TABLE dbo.LostItems ADD ImageUrl NVARCHAR(300) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.LostItems', 'FinderName') IS NULL
                    BEGIN
                        ALTER TABLE dbo.LostItems ADD FinderName NVARCHAR(80) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.LostItems', 'Phone') IS NULL
                    BEGIN
                        ALTER TABLE dbo.LostItems ADD Phone NVARCHAR(20) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.LostItems', 'ShowPhone') IS NULL
                    BEGIN
                        ALTER TABLE dbo.LostItems ADD ShowPhone BIT NOT NULL CONSTRAINT DF_LostItems_ShowPhone DEFAULT 0 WITH VALUES;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_LostItems_UserId' AND object_id = OBJECT_ID('dbo.LostItems'))
                    BEGIN
                        CREATE INDEX IX_LostItems_UserId ON dbo.LostItems(UserId);
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.LostItems', 'ReviewStatus') IS NULL
                    BEGIN
                        ALTER TABLE dbo.LostItems ADD ReviewStatus NVARCHAR(20) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.LostItems', 'RejectReason') IS NULL
                    BEGIN
                        ALTER TABLE dbo.LostItems ADD RejectReason NVARCHAR(500) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.LostItems', 'DeliveredAt') IS NULL
                    BEGIN
                        ALTER TABLE dbo.LostItems ADD DeliveredAt DATETIME2(3) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.LostItems', 'DeliveredByAdminId') IS NULL
                    BEGIN
                        ALTER TABLE dbo.LostItems ADD DeliveredByAdminId BIGINT NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.LostItems', 'DeliveryClaimantName') IS NULL
                    BEGIN
                        ALTER TABLE dbo.LostItems ADD DeliveryClaimantName NVARCHAR(120) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.LostItems', 'DeliveryClaimantId') IS NULL
                    BEGIN
                        ALTER TABLE dbo.LostItems ADD DeliveryClaimantId NVARCHAR(100) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.LostItems', 'DeliveryNote') IS NULL
                    BEGIN
                        ALTER TABLE dbo.LostItems ADD DeliveryNote NVARCHAR(500) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.LostItems', 'ReviewStatus') IS NOT NULL
                    BEGIN
                        UPDATE dbo.LostItems SET ReviewStatus = N'approved' WHERE ReviewStatus IS NULL OR LTRIM(RTRIM(ReviewStatus)) = N'';
                        IF NOT EXISTS (SELECT 1 FROM sys.default_constraints WHERE name = 'DF_LostItems_ReviewStatus' AND parent_object_id = OBJECT_ID('dbo.LostItems'))
                        BEGIN
                            ALTER TABLE dbo.LostItems ADD CONSTRAINT DF_LostItems_ReviewStatus DEFAULT N'pending' FOR ReviewStatus WITH VALUES;
                        END
                        IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.LostItems') AND name = 'ReviewStatus' AND is_nullable = 1)
                        BEGIN
                            ALTER TABLE dbo.LostItems ALTER COLUMN ReviewStatus NVARCHAR(20) NOT NULL;
                        END
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'FoundItems' AND schema_id = SCHEMA_ID('dbo'))
                    BEGIN
                        CREATE TABLE dbo.FoundItems (
                            FoundItemId BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
                            UserId BIGINT NOT NULL,
                            Title NVARCHAR(150) NOT NULL,
                            Description NVARCHAR(1000) NULL,
                            Category NVARCHAR(100) NULL,
                            Location NVARCHAR(200) NULL,
                            FoundDate DATETIME2(3) NULL,
                            HandoverInfo NVARCHAR(300) NULL,
                            ImageUrl NVARCHAR(300) NULL,
                            FinderName NVARCHAR(80) NULL,
                            Phone NVARCHAR(20) NULL,
                            ShowPhone BIT NOT NULL CONSTRAINT DF_FoundItems_ShowPhone DEFAULT 0,
                            Status NVARCHAR(30) NOT NULL CONSTRAINT DF_FoundItems_Status DEFAULT N'OPEN',
                            ReviewStatus NVARCHAR(20) NOT NULL CONSTRAINT DF_FoundItems_ReviewStatus DEFAULT N'pending',
                            RejectReason NVARCHAR(500) NULL,
                            DeliveredAt DATETIME2(3) NULL,
                            DeliveredByAdminId BIGINT NULL,
                            DeliveryClaimantName NVARCHAR(120) NULL,
                            DeliveryClaimantId NVARCHAR(100) NULL,
                            DeliveryNote NVARCHAR(500) NULL,
                            CreatedAt DATETIME2(3) NOT NULL CONSTRAINT DF_FoundItems_CreatedAt DEFAULT SYSUTCDATETIME(),
                            CONSTRAINT FK_FoundItems_Users FOREIGN KEY (UserId) REFERENCES dbo.Users(UserId)
                        );
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'Category') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD Category NVARCHAR(100) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'HandoverInfo') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD HandoverInfo NVARCHAR(300) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'ImageUrl') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD ImageUrl NVARCHAR(300) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'FinderName') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD FinderName NVARCHAR(80) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'Phone') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD Phone NVARCHAR(20) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'ShowPhone') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD ShowPhone BIT NOT NULL CONSTRAINT DF_FoundItems_ShowPhone DEFAULT 0 WITH VALUES;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_FoundItems_UserId' AND object_id = OBJECT_ID('dbo.FoundItems'))
                    BEGIN
                        CREATE INDEX IX_FoundItems_UserId ON dbo.FoundItems(UserId);
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'ReviewStatus') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD ReviewStatus NVARCHAR(20) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'RejectReason') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD RejectReason NVARCHAR(500) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'DeliveredAt') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD DeliveredAt DATETIME2(3) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'DeliveredByAdminId') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD DeliveredByAdminId BIGINT NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'DeliveryClaimantName') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD DeliveryClaimantName NVARCHAR(120) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'DeliveryClaimantId') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD DeliveryClaimantId NVARCHAR(100) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'DeliveryNote') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD DeliveryNote NVARCHAR(500) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'ReviewStatus') IS NOT NULL
                    BEGIN
                        UPDATE dbo.FoundItems SET ReviewStatus = N'approved' WHERE ReviewStatus IS NULL OR LTRIM(RTRIM(ReviewStatus)) = N'';
                        IF NOT EXISTS (SELECT 1 FROM sys.default_constraints WHERE name = 'DF_FoundItems_ReviewStatus' AND parent_object_id = OBJECT_ID('dbo.FoundItems'))
                        BEGIN
                            ALTER TABLE dbo.FoundItems ADD CONSTRAINT DF_FoundItems_ReviewStatus DEFAULT N'pending' FOR ReviewStatus WITH VALUES;
                        END
                        IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.FoundItems') AND name = 'ReviewStatus' AND is_nullable = 1)
                        BEGIN
                            ALTER TABLE dbo.FoundItems ALTER COLUMN ReviewStatus NVARCHAR(20) NOT NULL;
                        END
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'PublicationStatus') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD PublicationStatus NVARCHAR(20) NOT NULL CONSTRAINT DF_FoundItems_PublicationStatus DEFAULT N'PUBLISHED' WITH VALUES;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'HandoverOffice') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD HandoverOffice NVARCHAR(200) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'LocationTags') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD LocationTags NVARCHAR(300) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'PublishedAt') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD PublishedAt DATETIME2(3) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'UpdatedAt') IS NULL
                    BEGIN
                        ALTER TABLE dbo.FoundItems ADD UpdatedAt DATETIME2(3) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.FoundItems', 'PublicationStatus') IS NOT NULL
                    BEGIN
                        UPDATE dbo.FoundItems SET PublicationStatus = N'PUBLISHED' WHERE PublicationStatus IS NULL OR LTRIM(RTRIM(PublicationStatus)) = N'';
                        UPDATE dbo.FoundItems SET PublishedAt = CreatedAt WHERE PublishedAt IS NULL AND PublicationStatus = N'PUBLISHED';
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'Reports' AND schema_id = SCHEMA_ID('dbo'))
                    BEGIN
                        CREATE TABLE dbo.Reports (
                            ReportId BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
                            UserId BIGINT NOT NULL,
                            LostItemId BIGINT NULL,
                            FoundItemId BIGINT NULL,
                            ReportType NVARCHAR(30) NOT NULL,
                            Notes NVARCHAR(1000) NULL,
                            Status NVARCHAR(30) NOT NULL CONSTRAINT DF_Reports_Status DEFAULT N'OPEN',
                            ReviewStatus NVARCHAR(20) NOT NULL CONSTRAINT DF_Reports_ReviewStatus DEFAULT N'pending',
                            RejectReason NVARCHAR(500) NULL,
                            ReviewedByAdminId BIGINT NULL,
                            ReviewedAt DATETIME2(3) NULL,
                            CreatedAt DATETIME2(3) NOT NULL CONSTRAINT DF_Reports_CreatedAt DEFAULT SYSUTCDATETIME(),
                            CONSTRAINT FK_Reports_Users FOREIGN KEY (UserId) REFERENCES dbo.Users(UserId),
                            CONSTRAINT FK_Reports_LostItems FOREIGN KEY (LostItemId) REFERENCES dbo.LostItems(LostItemId),
                            CONSTRAINT FK_Reports_FoundItems FOREIGN KEY (FoundItemId) REFERENCES dbo.FoundItems(FoundItemId)
                        );
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_Reports_UserId' AND object_id = OBJECT_ID('dbo.Reports'))
                    BEGIN
                        CREATE INDEX IX_Reports_UserId ON dbo.Reports(UserId);
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.Reports', 'ReviewStatus') IS NULL
                    BEGIN
                        ALTER TABLE dbo.Reports ADD ReviewStatus NVARCHAR(20) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.Reports', 'RejectReason') IS NULL
                    BEGIN
                        ALTER TABLE dbo.Reports ADD RejectReason NVARCHAR(500) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.Reports', 'ReviewedByAdminId') IS NULL
                    BEGIN
                        ALTER TABLE dbo.Reports ADD ReviewedByAdminId BIGINT NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.Reports', 'ReviewedAt') IS NULL
                    BEGIN
                        ALTER TABLE dbo.Reports ADD ReviewedAt DATETIME2(3) NULL;
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF COL_LENGTH('dbo.Reports', 'ReviewStatus') IS NOT NULL
                    BEGIN
                        UPDATE dbo.Reports SET ReviewStatus = N'approved' WHERE ReviewStatus IS NULL OR LTRIM(RTRIM(ReviewStatus)) = N'';
                        IF NOT EXISTS (SELECT 1 FROM sys.default_constraints WHERE name = 'DF_Reports_ReviewStatus' AND parent_object_id = OBJECT_ID('dbo.Reports'))
                        BEGIN
                            ALTER TABLE dbo.Reports ADD CONSTRAINT DF_Reports_ReviewStatus DEFAULT N'pending' FOR ReviewStatus WITH VALUES;
                        END
                        IF EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('dbo.Reports') AND name = 'ReviewStatus' AND is_nullable = 1)
                        BEGIN
                            ALTER TABLE dbo.Reports ALTER COLUMN ReviewStatus NVARCHAR(20) NOT NULL;
                        END
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'AuthSessions' AND schema_id = SCHEMA_ID('dbo'))
                    BEGIN
                        CREATE TABLE dbo.AuthSessions (
                            SessionId BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
                            UserId BIGINT NOT NULL,
                            TokenHash NVARCHAR(64) NOT NULL,
                            ExpiresAt DATETIME2(3) NOT NULL,
                            CreatedAt DATETIME2(3) NOT NULL CONSTRAINT DF_AuthSessions_CreatedAt DEFAULT SYSUTCDATETIME(),
                            RevokedAt DATETIME2(3) NULL,
                            CONSTRAINT FK_AuthSessions_Users FOREIGN KEY (UserId) REFERENCES dbo.Users(UserId)
                        );
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UQ_AuthSessions_TokenHash' AND object_id = OBJECT_ID('dbo.AuthSessions'))
                    BEGIN
                        CREATE UNIQUE INDEX UQ_AuthSessions_TokenHash ON dbo.AuthSessions(TokenHash);
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_AuthSessions_UserId' AND object_id = OBJECT_ID('dbo.AuthSessions'))
                    BEGIN
                        CREATE INDEX IX_AuthSessions_UserId ON dbo.AuthSessions(UserId);
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'PasswordResetTokens' AND schema_id = SCHEMA_ID('dbo'))
                    BEGIN
                        CREATE TABLE dbo.PasswordResetTokens (
                            TokenId BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
                            UserId BIGINT NOT NULL,
                            TokenHash NVARCHAR(64) NOT NULL,
                            ExpiresAt DATETIME2(3) NOT NULL,
                            UsedAt DATETIME2(3) NULL,
                            RevokedAt DATETIME2(3) NULL,
                            CreatedAt DATETIME2(3) NOT NULL CONSTRAINT DF_PasswordResetTokens_CreatedAt DEFAULT SYSUTCDATETIME(),
                            CONSTRAINT FK_PasswordResetTokens_Users FOREIGN KEY (UserId) REFERENCES dbo.Users(UserId)
                        );
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UQ_PasswordResetTokens_TokenHash' AND object_id = OBJECT_ID('dbo.PasswordResetTokens'))
                    BEGIN
                        CREATE UNIQUE INDEX UQ_PasswordResetTokens_TokenHash ON dbo.PasswordResetTokens(TokenHash);
                    END
                    """.trimIndent()
                )

                statement.executeUpdate(
                    """
                    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_PasswordResetTokens_UserId' AND object_id = OBJECT_ID('dbo.PasswordResetTokens'))
                    BEGIN
                        CREATE INDEX IX_PasswordResetTokens_UserId ON dbo.PasswordResetTokens(UserId);
                    END
                    """.trimIndent()
                )
            }
        }
    }
}
