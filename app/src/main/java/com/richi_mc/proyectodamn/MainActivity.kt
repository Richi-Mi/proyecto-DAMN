package com.richi_mc.proyectodamn

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.forEach
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.richi_mc.proyectodamn.databinding.ActivityMainBinding
import com.richi_mc.proyectodamn.notificaciones.Recordatorios

class MainActivity : AppCompatActivity() {

    private lateinit var navController: NavController
    private lateinit var appBarConfiguration: AppBarConfiguration

    // Si el usuario lo niega, los recordatorios simplemente no se muestran.
    private val pedirPermisoNotificaciones =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // La barra superior es oscura en ambos temas, así que los íconos de la barra de estado van claros.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        val binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        // La barra superior toma el inset de arriba (fitsSystemWindows); aquí se reserva el de abajo,
        // que también cubre el teclado para que no tape los formularios.
        ViewCompat.setOnApplyWindowInsetsListener(binding.contenido) { v, insets ->
            val barras = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            v.setPadding(barras.left, 0, barras.right, barras.bottom)
            insets
        }

        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHost.navController

        // Todas las pantallas del menú son de primer nivel: siempre se muestra el ícono de hamburguesa.
        appBarConfiguration = AppBarConfiguration(
            setOf(
                R.id.inicioFragment,
                R.id.anadirEventoFragment,
                R.id.consultarFragment,
                R.id.calendarioFragment,
                R.id.respaldoFragment,
                R.id.restaurarFragment,
                R.id.configuracionFragment,
                R.id.acercaDeFragment,
            ),
            binding.drawerLayout,
        )
        setupActionBarWithNavController(navController, appBarConfiguration)
        binding.navView.setupWithNavController(navController)
        binding.bottomNav.setupWithNavController(navController)

        // NavigationUI solo marca las pestañas que son destinos de la barra inferior; en las demás
        // pantallas (Calendario, Respaldo, Configuración...) se quedaba marcada la anterior.
        navController.addOnDestinationChangedListener { _, destino, _ ->
            val menu = binding.bottomNav.menu
            if (menu.findItem(destino.id) == null) {
                // Con el grupo no exclusivo se pueden desmarcar todas las pestañas.
                menu.setGroupCheckable(0, true, false)
                menu.forEach { it.isChecked = false }
                menu.setGroupCheckable(0, true, true)
            }
        }

        // "Salir" no es un destino del grafo: cierra la app.
        binding.navView.menu.findItem(R.id.salir).setOnMenuItemClickListener { finish(); true }
        binding.bottomNav.menu.findItem(R.id.salir).setOnMenuItemClickListener { finish(); true }

        Recordatorios.crearCanal(this)
        if (savedInstanceState == null) pedirPermisoNotificacionesSiFalta()
    }

    /** Desde Android 13 las notificaciones requieren permiso en tiempo de ejecución. */
    private fun pedirPermisoNotificacionesSiFalta() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            pedirPermisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onSupportNavigateUp(): Boolean =
        navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
}
