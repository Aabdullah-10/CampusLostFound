IF DB_ID(N'CampusLostFoundDB') IS NULL
BEGIN
    CREATE DATABASE CampusLostFoundDB;
END
GO

USE CampusLostFoundDB;
GO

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
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UQ_Users_Email' AND object_id = OBJECT_ID('dbo.Users'))
BEGIN
    CREATE UNIQUE INDEX UQ_Users_Email ON dbo.Users(Email);
END
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UQ_Users_PhoneNumber' AND object_id = OBJECT_ID('dbo.Users'))
BEGIN
    CREATE UNIQUE INDEX UQ_Users_PhoneNumber ON dbo.Users(PhoneNumber);
END
GO

IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'LostItems' AND schema_id = SCHEMA_ID('dbo'))
BEGIN
    CREATE TABLE dbo.LostItems (
        LostItemId BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        UserId BIGINT NOT NULL,
        Title NVARCHAR(150) NOT NULL,
        Description NVARCHAR(1000) NULL,
        Location NVARCHAR(200) NULL,
        LostDate DATETIME2(3) NULL,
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
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_LostItems_UserId' AND object_id = OBJECT_ID('dbo.LostItems'))
BEGIN
    CREATE INDEX IX_LostItems_UserId ON dbo.LostItems(UserId);
END
GO

IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'FoundItems' AND schema_id = SCHEMA_ID('dbo'))
BEGIN
    CREATE TABLE dbo.FoundItems (
        FoundItemId BIGINT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        UserId BIGINT NOT NULL,
        Title NVARCHAR(150) NOT NULL,
        Description NVARCHAR(1000) NULL,
        Location NVARCHAR(200) NULL,
        FoundDate DATETIME2(3) NULL,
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
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_FoundItems_UserId' AND object_id = OBJECT_ID('dbo.FoundItems'))
BEGIN
    CREATE INDEX IX_FoundItems_UserId ON dbo.FoundItems(UserId);
END
GO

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
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_Reports_UserId' AND object_id = OBJECT_ID('dbo.Reports'))
BEGIN
    CREATE INDEX IX_Reports_UserId ON dbo.Reports(UserId);
END
GO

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
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UQ_AuthSessions_TokenHash' AND object_id = OBJECT_ID('dbo.AuthSessions'))
BEGIN
    CREATE UNIQUE INDEX UQ_AuthSessions_TokenHash ON dbo.AuthSessions(TokenHash);
END
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_AuthSessions_UserId' AND object_id = OBJECT_ID('dbo.AuthSessions'))
BEGIN
    CREATE INDEX IX_AuthSessions_UserId ON dbo.AuthSessions(UserId);
END
GO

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
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UQ_PasswordResetTokens_TokenHash' AND object_id = OBJECT_ID('dbo.PasswordResetTokens'))
BEGIN
    CREATE UNIQUE INDEX UQ_PasswordResetTokens_TokenHash ON dbo.PasswordResetTokens(TokenHash);
END
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_PasswordResetTokens_UserId' AND object_id = OBJECT_ID('dbo.PasswordResetTokens'))
BEGIN
    CREATE INDEX IX_PasswordResetTokens_UserId ON dbo.PasswordResetTokens(UserId);
END
GO
