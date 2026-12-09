# ZY ANTENNA LAB DESKTOP — Agente Complementario para Windows

Aplicación complementaria local para Windows 10/11 que recibe trabajos de simulación NEC-2 y diagnóstico desde la app Android **ZY Antenna Lab** exclusivamente por red local (LAN Wi-Fi o Ethernet), sin servidores externos.

## Requisitos
- Python 3.10+ (o ejecutable compilado con PyInstaller)
- Opcional: `nec2c` instalado en PATH para ejecutar mallas MoM completas.

## Ejecución en Windows
```powershell
python zy_antenna_desktop.py
```

## Protocolo LAN Local
- Puerto por defecto: `TCP/9480`
- Comandos JSON soportados:
  - `PING`: Verifica disponibilidad del agente Windows.
  - `RUN_NEC2`: Recibe el deck NEC-2 generado desde el móvil (`ElectromagneticSolver.generateNec2Deck`) y devuelve métricas de simulación.
- Tramas cifradas con prefijo `ENC:` utilizan AES-256-GCM con PBKDF2-HMAC-SHA256 compartido en red local.
