-- PlayGrid local MySQL bootstrap (runs once on fresh Docker volume)
CREATE DATABASE IF NOT EXISTS playgrid
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

CREATE DATABASE IF NOT EXISTS playgrid_test
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;
