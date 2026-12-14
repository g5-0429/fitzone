# FitZone Member Manager

A simple Java command-line application that stores member records in MySQL
(`fitzone1` by default). On startup, it creates the target database and
`members` table if they do not exist.

## Features

- Add, view, find by ID, search (name/phone/email), update status, and remove members
- Choose a Basic, Standard, or Premium plan
- Store active/inactive status, fees received, start date, and validity date
- Validate field lengths, phone/email format, fees, and validity dates

## Quick Start (Windows)

```powershell
.\run.bat
```

Or compile and run manually:

```powershell
javac -cp "lib\*" -d bin src\*.java
java -cp "bin;lib\*" App
```

If `MYSQL_USER` or `MYSQL_PASSWORD` are not set in your environment, the app
prompts for them at startup. To skip prompting:

```powershell
$env:MYSQL_USER = "your-mysql-username"
$env:MYSQL_PASSWORD = "your-mysql-password"
```

To use another MySQL host, port, or database name:

```powershell
$env:MYSQL_URL = "jdbc:mysql://localhost:3307/fitzone1?serverTimezone=UTC"
```
