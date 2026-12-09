package com.example.core

import androidx.compose.runtime.compositionLocalOf

enum class AppLanguage(val code: String, val displayName: String) {
    SPANISH("es", "Español"),
    ENGLISH("en", "English")
}

data class AppCopy(
    val appTitle: String,
    val tagline: String,
    val offlineBadge: String,
    val navHome: String,
    val navProjects: String,
    val navTools: String,
    val navSettings: String,
    val moduleDesigner: String,
    val moduleAnalyzer: String,
    val module3d: String,
    val moduleRfLab: String,
    val moduleBuilder: String,
    val moduleAi: String,
    val moduleCoaxial: String,
    val moduleAlignment: String,
    val moduleDiagnostics: String,
    val moduleDevices: String,
    val moduleFreqCalc: String,
    val moduleCellTowerMap: String,
    val moduleInternetSources: String,
    val onlineBadge: String,
    val calculatedLabel: String,
    val simulatedLabel: String,
    val measuredLabel: String,
    val safetyWarningTitle: String,
    val safetyWarningBody: String,
    val noHardwareConnected: String
)

object LocalizationStrings {
    val spanish = AppCopy(
        appTitle = "ZY ANTENNA LAB",
        tagline = "Engineering Beyond Signal",
        offlineBadge = "Modo Offline",
        navHome = "Inicio",
        navProjects = "Proyectos",
        navTools = "Herramientas",
        navSettings = "Ajustes",
        moduleDesigner = "Diseñador de Antenas",
        moduleAnalyzer = "Analizador LTE/5G",
        module3d = "Modelado 3D",
        moduleRfLab = "Laboratorio RF",
        moduleBuilder = "Constructor de Antenas",
        moduleAi = "IA Engineer",
        moduleCoaxial = "Calculadora Coaxial",
        moduleAlignment = "Alineador Direccional",
        moduleDiagnostics = "Diagnóstico Inteligente",
        moduleDevices = "Gestor de Dispositivos",
        moduleFreqCalc = "Calculadora Frecuencias",
        moduleCellTowerMap = "Cell Tower Map",
        moduleInternetSources = "Internet & Data Sources",
        onlineBadge = "Modo Online",
        calculatedLabel = "CALCULADO",
        simulatedLabel = "SIMULADO",
        measuredLabel = "MEDIDO",
        safetyWarningTitle = "Seguridad RF, Eléctrica y Trabajo en Altura",
        safetyWarningBody = "Esta herramienta es exclusivamente de análisis y recepción. No transmita RF sin licencia ni exceda límites SAR. Desconecte equipos antes de manipular conectores, use protección contra descargas atmosféricas y arnés certificado en mástiles o tejados.",
        noHardwareConnected = "Sin instrumento RF físico conectado. Conecte un VNA, analizador o módem por USB OTG, Bluetooth o LAN."
    )

    val english = AppCopy(
        appTitle = "ZY ANTENNA LAB",
        tagline = "Engineering Beyond Signal",
        offlineBadge = "Offline Mode",
        navHome = "Home",
        navProjects = "Projects",
        navTools = "Tools",
        navSettings = "Settings",
        moduleDesigner = "Antenna Designer",
        moduleAnalyzer = "LTE/5G Analyzer",
        module3d = "3D Modeling",
        moduleRfLab = "RF Test Lab",
        moduleBuilder = "Build Lab",
        moduleAi = "AI Engineer",
        moduleCoaxial = "Coaxial Calculator",
        moduleAlignment = "Antenna Alignment",
        moduleDiagnostics = "Smart Diagnostics",
        moduleDevices = "Device Manager",
        moduleFreqCalc = "Frequency Calculator",
        moduleCellTowerMap = "Cell Tower Map",
        moduleInternetSources = "Internet & Data Sources",
        onlineBadge = "Online Mode",
        calculatedLabel = "CALCULATED",
        simulatedLabel = "SIMULATED",
        measuredLabel = "MEASURED",
        safetyWarningTitle = "RF, Electrical & Rooftop Safety",
        safetyWarningBody = "This platform is for RF analysis and reception only. Never transmit without authorization. Disconnect power before servicing coaxial feeds, install proper lightning arrestors, and use certified fall-arrest gear on roofs or towers.",
        noHardwareConnected = "No physical RF instrument connected. Connect a VNA, spectrum analyzer, or modem via USB OTG, Bluetooth, or local LAN."
    )

    fun forLanguage(language: AppLanguage): AppCopy =
        if (language == AppLanguage.ENGLISH) english else spanish
}

val LocalAppCopy = compositionLocalOf { LocalizationStrings.spanish }
