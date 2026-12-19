package com.campuslostfound.backend.database

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.ktor.server.config.ApplicationConfig
import java.io.File
import java.sql.Connection

object DatabaseFactory {
    private lateinit var dataSource: HikariDataSource
    private val envFileValues: Map<String, String> by lazy { loadEnvFile() }

    fun init(config: ApplicationConfig) {
        val host = env("DB_HOST") ?: config.property("db.host").getString()
        val port = env("DB_PORT") ?: config.property("db.port").getString()
        val name = env("DB_NAME") ?: config.property("db.name").getString()
        val user = env("DB_USER") ?: config.property("db.user").getString()
        val password = env("DB_PASSWORD") ?: config.property("db.password").getString()
        val integratedSecurity = (env("DB_INTEGRATED_SECURITY") ?: config.property("db.integratedSecurity").getString()).toBoolean()
        val encrypt = env("DB_ENCRYPT") ?: config.property("db.encrypt").getString()
        val trustServerCertificate = env("DB_TRUST_SERVER_CERT") ?: config.property("db.trustServerCertificate").getString()

        val jdbcUrl = buildString {
            append("jdbc:sqlserver://")
            append(host)
            append(":")
            append(port)
            append(";databaseName=")
            append(name)
            append(";encrypt=")
            append(encrypt)
            append(";trustServerCertificate=")
            append(trustServerCertificate)
            if (integratedSecurity) {
                append(";integratedSecurity=true")
            }
        }

        val hikariConfig = HikariConfig().apply {
            this.jdbcUrl = jdbcUrl
            driverClassName = "com.microsoft.sqlserver.jdbc.SQLServerDriver"
            if (!integratedSecurity) {
                this.username = user
                this.password = password
            }
            maximumPoolSize = 10
            minimumIdle = 2
            connectionTimeout = 10000
            validationTimeout = 5000
            isAutoCommit = true
        }
        dataSource = HikariDataSource(hikariConfig)
    }

    private fun env(name: String): String? {
        System.getenv(name)?.takeIf { it.isNotBlank() }?.let { return it }
        return envFileValues[name]?.takeIf { it.isNotBlank() }
    }

    private fun loadEnvFile(): Map<String, String> {
        val candidates = listOf(File(".env"), File("backend/.env"))
        val file = candidates.firstOrNull { it.exists() && it.isFile } ?: return emptyMap()
        return file.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("=") }
            .associate {
                val idx = it.indexOf('=')
                val key = it.substring(0, idx).trim()
                val value = it.substring(idx + 1).trim()
                key to value
            }
    }

    fun connection(): Connection = dataSource.connection

    fun close() {
        if (::dataSource.isInitialized) {
            dataSource.close()
        }
    }

    fun isInitialized(): Boolean = ::dataSource.isInitialized
}
