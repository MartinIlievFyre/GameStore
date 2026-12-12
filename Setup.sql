-- Run only for initial setup in SQL Server Management Studio.
IF DB_ID(N'gamestore') IS NULL EXEC(N'CREATE DATABASE gamestore');
GO
USE gamestore;
GO
IF DB_NAME() = N'gamestore' AND OBJECT_ID(N'dbo.games', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.games (
        id int NOT NULL PRIMARY KEY,
        title varchar(50),
        genre varchar(50),
        price float,
        quantity int
    );
    INSERT INTO dbo.games (id,title,genre,price,quantity) VALUES
        (1,'Hades','Action',24.99,8),
        (2,'Stardew Valley','Simulation',14.99,12),
        (3,'Gran Turismo 7','Racing',59.90,0);
END;
GO
