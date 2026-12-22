USE CampusLostFoundDB;
GO

IF COL_LENGTH('dbo.Users', 'Role') IS NULL
BEGIN
    ALTER TABLE dbo.Users ADD Role NVARCHAR(20) NOT NULL CONSTRAINT DF_Users_Role DEFAULT N'student' WITH VALUES;
END
GO

IF NOT EXISTS (SELECT 1 FROM dbo.Users WHERE Email = N'admin@campuslostfound.local')
   AND NOT EXISTS (SELECT 1 FROM dbo.Users WHERE PhoneNumber = N'01000000000')
BEGIN
    INSERT INTO dbo.Users (FullName, Email, PhoneNumber, PasswordHash, Role)
    VALUES (N'مدير النظام', N'admin@campuslostfound.local', N'01000000000', N'$2a$10$WOANcjv5kLGVYTaKLvMYF.67J32n.NwvXtttZXlddyPJy0okePTGm', N'admin');
END
GO

IF COL_LENGTH('dbo.LostItems', 'ReviewStatus') IS NULL
BEGIN
    ALTER TABLE dbo.LostItems ADD ReviewStatus NVARCHAR(20) NULL;
END
GO

IF COL_LENGTH('dbo.LostItems', 'RejectReason') IS NULL
BEGIN
    ALTER TABLE dbo.LostItems ADD RejectReason NVARCHAR(500) NULL;
END
GO

IF COL_LENGTH('dbo.LostItems', 'DeliveredAt') IS NULL
BEGIN
    ALTER TABLE dbo.LostItems ADD DeliveredAt DATETIME2(3) NULL;
END
GO

IF COL_LENGTH('dbo.LostItems', 'DeliveredByAdminId') IS NULL
BEGIN
    ALTER TABLE dbo.LostItems ADD DeliveredByAdminId BIGINT NULL;
END
GO

IF COL_LENGTH('dbo.LostItems', 'DeliveryClaimantName') IS NULL
BEGIN
    ALTER TABLE dbo.LostItems ADD DeliveryClaimantName NVARCHAR(120) NULL;
END
GO

IF COL_LENGTH('dbo.LostItems', 'DeliveryClaimantId') IS NULL
BEGIN
    ALTER TABLE dbo.LostItems ADD DeliveryClaimantId NVARCHAR(100) NULL;
END
GO

IF COL_LENGTH('dbo.LostItems', 'DeliveryNote') IS NULL
BEGIN
    ALTER TABLE dbo.LostItems ADD DeliveryNote NVARCHAR(500) NULL;
END
GO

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
GO

IF COL_LENGTH('dbo.FoundItems', 'ReviewStatus') IS NULL
BEGIN
    ALTER TABLE dbo.FoundItems ADD ReviewStatus NVARCHAR(20) NULL;
END
GO

IF COL_LENGTH('dbo.FoundItems', 'RejectReason') IS NULL
BEGIN
    ALTER TABLE dbo.FoundItems ADD RejectReason NVARCHAR(500) NULL;
END
GO

IF COL_LENGTH('dbo.FoundItems', 'DeliveredAt') IS NULL
BEGIN
    ALTER TABLE dbo.FoundItems ADD DeliveredAt DATETIME2(3) NULL;
END
GO

IF COL_LENGTH('dbo.FoundItems', 'DeliveredByAdminId') IS NULL
BEGIN
    ALTER TABLE dbo.FoundItems ADD DeliveredByAdminId BIGINT NULL;
END
GO

IF COL_LENGTH('dbo.FoundItems', 'DeliveryClaimantName') IS NULL
BEGIN
    ALTER TABLE dbo.FoundItems ADD DeliveryClaimantName NVARCHAR(120) NULL;
END
GO

IF COL_LENGTH('dbo.FoundItems', 'DeliveryClaimantId') IS NULL
BEGIN
    ALTER TABLE dbo.FoundItems ADD DeliveryClaimantId NVARCHAR(100) NULL;
END
GO

IF COL_LENGTH('dbo.FoundItems', 'DeliveryNote') IS NULL
BEGIN
    ALTER TABLE dbo.FoundItems ADD DeliveryNote NVARCHAR(500) NULL;
END
GO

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
GO

IF COL_LENGTH('dbo.Reports', 'ReviewStatus') IS NULL
BEGIN
    ALTER TABLE dbo.Reports ADD ReviewStatus NVARCHAR(20) NULL;
END
GO

IF COL_LENGTH('dbo.Reports', 'RejectReason') IS NULL
BEGIN
    ALTER TABLE dbo.Reports ADD RejectReason NVARCHAR(500) NULL;
END
GO

IF COL_LENGTH('dbo.Reports', 'ReviewedByAdminId') IS NULL
BEGIN
    ALTER TABLE dbo.Reports ADD ReviewedByAdminId BIGINT NULL;
END
GO

IF COL_LENGTH('dbo.Reports', 'ReviewedAt') IS NULL
BEGIN
    ALTER TABLE dbo.Reports ADD ReviewedAt DATETIME2(3) NULL;
END
GO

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
GO
