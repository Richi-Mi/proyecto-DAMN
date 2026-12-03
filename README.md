# Organizador de Eventos

Aplicación Android nativa, programada en Kotlin, para llevar el control de las tareas y actividades de una persona: reuniones, entregas de proyecto, prácticas, exámenes y otros eventos, con estatus, ubicación, contacto y recordatorio.

Proyecto final de **Desarrollo de Aplicaciones Móviles Nativas** (7.º semestre), Escuela Superior de Cómputo (ESCOM) – IPN.
Autores: José Ricardo Mendoza Castañeda y Alan Gonzalez Lopez.

## Estado del proyecto

**Entrega final.** Todas las funciones del proyecto están implementadas: eventos guardados en SQLite, Añadir con mapa y contactos, Consultar (filtros, búsqueda, modificar y eliminar), calendario con punto en los días con eventos, tipos de evento en Configuración, notificaciones de recordatorio, y respaldo y restauración en Google Drive, Dropbox o el teléfono.

| Revisión | Fecha | Alcance |
|---|---|---|
| Primer avance | Miércoles 4 de noviembre | Todas las pantallas, menú hamburguesa y datos de ejemplo |
| Segunda revisión | Miércoles 18 de noviembre | SQLite, fechas y horas, contactos, consultas, modificar y eliminar |
| Entrega final | Miércoles 9 de diciembre | Código fuente, APK y capturas en Teams |

## Requisitos

- Android Studio con soporte para Android Gradle Plugin 9.4.
- Android SDK 37 (compileSdk / targetSdk).
- Un dispositivo o emulador con **Android 10 (API 29)** o superior.
- JDK: Gradle descarga solo el que necesita (toolchain 25), no hace falta instalarlo a mano.

## Compilar y ejecutar

Desde la raíz del proyecto:

```bash
./gradlew assembleDebug     # genera app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug      # instala en el dispositivo o emulador conectado
./gradlew lint              # análisis estático de Android
./gradlew test              # pruebas unitarias
```

Otra opción es abrir la carpeta en Android Studio y presionar **Run**.

## Navegación

La app usa una sola Activity (`MainActivity`) que cambia de pantalla con fragments y el componente Navigation.

```
┌──────────────────────────────────────┐
│ ☰  Título de la pantalla             │  ← MaterialToolbar
├──────────────────────────────────────┤
│                                      │
│        Pantalla actual (fragment)    │  ← NavHostFragment
│                                      │
├──────────────────────────────────────┤
│   Inicio     Consultar     Salir     │  ← BottomNavigationView
└──────────────────────────────────────┘
```

**Menú hamburguesa** (texto e ícono): Añadir eventos · Consultar y modificar eventos · Mostrar calendario · Realizar respaldo · Restaurar datos · Configuración · Acerca de… · Salir.

**Barra inferior**: Inicio · Consultar · Salir.

"Salir" cierra la aplicación desde cualquiera de los dos menús.

## Pantallas

### Inicio
Pantalla de arranque con los **eventos de hoy y de los próximos 4 días**, en tarjetas con toda su información: categoría, estatus (con color), fecha y hora, contacto, ubicación y descripción.

`fragment_inicio.xml` · `item_evento.xml` · `ui/inicio/InicioFragment.kt`

### 1. Añadir eventos
Formulario para crear un evento:
- **Categoría**: chips de selección única (Reunión, Entrega de proyecto, Práctica, Examen, Otro).
- **Fecha y hora**: campos que abrirán `DatePickerDialog` y `TimePickerDialog`.
- **Descripción**: texto de hasta 200 caracteres.
- **Estatus**: menú desplegable (Pendiente, Realizado, Aplazado).
- **Ubicación**: campo con la dirección y botón *Seleccionar en el mapa*, que abre un mapa de OpenStreetMap (osmdroid) para tocar el lugar o buscar una dirección; la dirección se llena sola y se guardan las coordenadas.
- **Contacto**: campo y botón *Elegir de mis contactos* (agenda del celular).
- **Recordatorio**: Al momento, 10 minutos antes, 1 día antes o Sin recordatorio.
- Botón **Guardar evento**.

`fragment_anadir_evento.xml` · `ui/anadir/AnadirEventoFragment.kt`

### 2. Consultar y modificar eventos
- **Filtro por categoría**: menú desplegable que incluye "Todas las categorías".
- **Filtro por fecha** con cuatro modos, y cada modo muestra sus propios campos:
  - *Día*: una fecha (DatePicker).
  - *Rango*: fecha inicial y fecha final.
  - *Mes*: año y selector de mes.
  - *Año*: caja de texto numérica.
- Botones **Consultar** y **Limpiar filtros**, y un buscador dentro de los resultados.
- **Resultados** en tarjetas con categoría, estatus, fecha y hora, contacto, ubicación con botón *Ver mapa* (muestra el lugar en el mapa; si la dirección se escribió a mano, la busca) y descripción.
- El ícono de lápiz abre el diálogo **Modificar evento**: cambiar el estatus, el contacto o la ubicación, o eliminar el evento.

`fragment_consultar.xml` · `item_evento_consulta.xml` · `dialog_modificar_evento.xml` · `ui/consultar/ConsultarFragment.kt`

### 3. Mostrar calendario
Calendario mensual propio (cuadrícula de 6 semanas, con flechas para cambiar de mes) que marca con un **punto** los días que tienen eventos. Al elegir un día aparecen debajo sus eventos, y al tocar uno se abre una **hoja inferior** con el detalle completo: fecha, hora, contacto, ubicación, recordatorio y botón *Ver mapa*.

`fragment_calendario.xml` · `item_dia_calendario.xml` · `bottom_sheet_detalle_evento.xml` · `ui/calendario/CalendarioFragment.kt` · `ui/calendario/Mes.kt`

### 4. Realizar respaldo
- El respaldo es una copia de la base de datos completa (eventos y tipos de evento).
- Se guarda con el selector de archivos de Android, donde aparecen **Google Drive**, **Dropbox** (si sus apps están instaladas) y el almacenamiento del teléfono.
- Muestra el último respaldo hecho y lo que se va a respaldar.

`fragment_respaldo.xml` · `ui/respaldo/RespaldoFragment.kt` · `data/Respaldos.kt`

### 5. Restaurar datos
- Lista de los respaldos hechos en este teléfono con su fecha, número de eventos y tamaño.
- Botón para **buscar un respaldo** en Drive, Dropbox o el teléfono (por ejemplo, uno hecho en otro celular).
- Valida el archivo, pide confirmación (se reemplazan los eventos actuales) y vuelve a programar los recordatorios.

`fragment_restaurar.xml` · `item_respaldo.xml` · `ui/restaurar/RestaurarFragment.kt`

### 6. Configuración
Administración de los **tipos de evento**: lista de los tipos (por defecto Reunión, Entrega de proyecto, Práctica, Examen y Otro) con botón para eliminar, campo para agregar uno nuevo y opción para restablecer los tipos por defecto. Se guardan en la tabla `tipos_evento` y son las categorías que aparecen en Añadir y en el filtro de Consultar. Eliminar un tipo no borra los eventos que ya lo usan.

`fragment_configuracion.xml` · `item_tipo_evento.xml` · `ui/configuracion/ConfiguracionFragment.kt`

### 7. Acerca de
Nombre y versión de la app, descripción y datos del autor, la escuela y la materia.

`fragment_acerca_de.xml` · `ui/acerca/AcercaDeFragment.kt`

### Notificación
No aparece en el menú. Al guardar o modificar un evento se programa una alarma exacta (`AlarmManager`) según su recordatorio: al momento, 10 minutos antes o 1 día antes. La notificación usa el diseño personalizado `notification_evento.xml` (`RemoteViews`) con los datos del evento. Si el evento se elimina o se marca como realizado, la alarma se cancela, y las alarmas se vuelven a programar al reiniciar el teléfono. En Android 13 o superior la app pide el permiso de notificaciones al abrirse.

`notificaciones/Recordatorios.kt` · `ReceptorRecordatorio.kt` · `ReceptorArranque.kt`

## Estructura del código

```
app/src/main/
├── java/com/richi_mc/proyectodamn/
│   ├── MainActivity.kt          # Drawer, toolbar, barra inferior, navegación y permiso de notificaciones
│   ├── data/                    # SQLite (BaseDatos, repositorios) y respaldos
│   ├── notificaciones/          # Alarmas de recordatorio y receptores
│   ├── model/
│   │   ├── Evento.kt            # Evento + enums Estatus y Recordatorio
│   │   └── Respaldo.kt
│   └── ui/
│       ├── Formato.kt           # Formato de fechas (es-MX) y etiqueta de estatus
│       ├── adapters/            # Adaptadores de RecyclerView
│       ├── inicio/  anadir/  consultar/  calendario/  mapa/
│       └── respaldo/  restaurar/  configuracion/  acerca/
└── res/
    ├── layout/                  # Pantallas, tarjetas, diálogos y notificación
    ├── menu/                    # menu_drawer.xml y menu_bottom_nav.xml
    ├── navigation/nav_graph.xml # Destinos y títulos de cada pantalla
    ├── drawable/                # Íconos vectoriales Material
    ├── values/                  # Textos, listas, colores, estilos y tema
    └── values-night/            # Colores del modo oscuro
```

Detalles importantes:
- Los **ids de los menús** son iguales a los ids de los destinos de `nav_graph.xml`. Así es como `NavigationUI` sabe a qué pantalla ir. Si se agrega una pantalla, hay que usar el mismo id en los dos lugares.
- Todas las pantallas usan **ViewBinding** y están en **XML** (no Jetpack Compose).
- Los textos están en `res/values/strings.xml` y en `strings_notificaciones.xml`, `strings_calendario.xml`, `strings_tipos.xml`, `strings_mapa.xml` y `strings_respaldo.xml`. Las listas de categorías, estatus y meses están en `res/values/arrays.xml`.

## Tecnologías

- Kotlin (integrado en Android Gradle Plugin 9.4), Gradle 9.6 con catálogo de versiones (`gradle/libs.versions.toml`).
- Material Components 1.13 (Material 3) con paleta propia y modo oscuro.
- AndroidX Navigation 2.10 (fragments + `NavigationUI`).
- RecyclerView, ViewBinding, `java.time`.
- osmdroid 6.1 (mapas de OpenStreetMap), AlarmManager y Storage Access Framework.

## Pendientes

- Probar todo en un dispositivo o emulador y tomar las capturas para la entrega.
