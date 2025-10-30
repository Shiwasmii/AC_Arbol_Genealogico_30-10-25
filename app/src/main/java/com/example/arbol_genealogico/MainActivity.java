package com.example.arbol_genealogico;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import android.widget.LinearLayout;

public class MainActivity extends AppCompatActivity implements OnMapReadyCallback {

    private GoogleMap myMap;
    private ArrayList<Familiar> familiares = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private ListView listViewFamiliares;
    // private Button btnAgregarFamiliar; // referencia al botón de ejemplo
    private static final String PREFS_FAMILIARES = "prefs_familiares";
    private static final String KEY_LISTA = "lista_familiares";
    private Gson gson = new Gson();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        SupportMapFragment mapFragment = (SupportMapFragment)
                getSupportFragmentManager().findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        listViewFamiliares = findViewById(R.id.listViewFamiliares);

        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, familiaresToStringList());
        listViewFamiliares.setAdapter(adapter);

        listViewFamiliares.setOnItemClickListener((parent, view, position, id) -> {
            // Confirmar eliminación
            new AlertDialog.Builder(this)
                    .setTitle("Eliminar familiar")
                    .setMessage("¿Eliminar a " + familiares.get(position).nombre + "?")
                    .setPositiveButton("Sí", (dialog, which) -> {
                        familiares.remove(position);
                        actualizarVistaFamiliares();
                        renderFamiliares();
                    }).setNegativeButton("No", null)
                    .show();
        });

        // Elimina todo el bloque que dependía de btnAgregar, editTextNombre y editTextUbicacion
        // También elimina sus imports si ya no son usados más abajo

        actualizarVistaFamiliares();
        restaurarFamiliares();
    }

    @Override
    protected void onPause() {
        super.onPause();
        guardarFamiliares();
    }

    private void actualizarVistaFamiliares() {
        adapter.clear();
        adapter.addAll(familiaresToStringList());
        adapter.notifyDataSetChanged();
    }

    private ArrayList<String> familiaresToStringList() {
        ArrayList<String> lista = new ArrayList<>();
        for(Familiar fam : familiares) {
            lista.add(fam.nombre + " (" + fam.parentesco + ") [" + fam.lat + ", " + fam.lng + "]");
        }
        return lista;
    }

    private void guardarFamiliares() {
        SharedPreferences prefs = getSharedPreferences(PREFS_FAMILIARES, MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        String json = gson.toJson(familiares);
        editor.putString(KEY_LISTA, json);
        editor.apply();
    }

    private void restaurarFamiliares() {
        SharedPreferences prefs = getSharedPreferences(PREFS_FAMILIARES, MODE_PRIVATE);
        String json = prefs.getString(KEY_LISTA, null);
        if (json != null) {
            Type tipoLista = new TypeToken<ArrayList<Familiar>>() {}.getType();
            ArrayList<Familiar> restaurados = gson.fromJson(json, tipoLista);
            if (restaurados != null) {
                familiares.clear();
                familiares.addAll(restaurados);
                actualizarVistaFamiliares();
            }
        }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        myMap = googleMap;
        LatLng ciudadNatal = new LatLng(-17.78629, -63.18117);
        myMap.moveCamera(CameraUpdateFactory.newLatLngZoom(ciudadNatal, 5f));
        renderFamiliares();

        myMap.setOnMapClickListener(new GoogleMap.OnMapClickListener() {
            private long lastClickTime = 0;
            private LatLng lastClickLatLng;

            @Override
            public void onMapClick(LatLng latLng) {
                long now = System.currentTimeMillis();
                if (lastClickLatLng != null && now - lastClickTime < 400 && distancia(latLng, lastClickLatLng) < 0.0002) {
                    // Doble click: mostrar diálogo para nombre y parentesco
                    mostrarDialogoAgregarFamiliar(latLng);
                }
                lastClickTime = now;
                lastClickLatLng = latLng;
            }
        });
    }

    // Calcula distancia entre taps
    private double distancia(LatLng a, LatLng b) {
        double dx = a.latitude - b.latitude;
        double dy = a.longitude - b.longitude;
        return Math.sqrt(dx*dx + dy*dy);
    }

    private void mostrarDialogoAgregarFamiliar(LatLng ubicacion) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Agregar familiar");
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        final EditText inputNombre = new EditText(this);
        inputNombre.setHint("Nombre");
        layout.addView(inputNombre);
        final EditText inputParentesco = new EditText(this);
        inputParentesco.setHint("Parentesco (Padre, Hijo, etc.)");
        layout.addView(inputParentesco);
        builder.setView(layout);
        builder.setPositiveButton("Agregar", (dialog, which) -> {
            String nombre = inputNombre.getText().toString().trim();
            String parentesco = inputParentesco.getText().toString().trim();
            if (!nombre.isEmpty() && !parentesco.isEmpty()) {
                Familiar fam = new Familiar(nombre, ubicacion.latitude, ubicacion.longitude, parentesco);
                familiares.add(fam);
                actualizarVistaFamiliares();
                renderFamiliares();
            } else {
                Toast.makeText(this, "Faltan datos", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("Cancelar", null);
        builder.show();
    }

    private void renderFamiliares() {
        if (myMap == null) return;
        myMap.clear();
        for (Familiar fam : familiares) {
            LatLng pos = new LatLng(fam.lat, fam.lng);
            myMap.addMarker(new MarkerOptions()
                .position(pos)
                .title(fam.nombre + " (" + fam.parentesco + ")")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));
        }
    }

    // Persistencia y restauración irán más adelante.

    public static class Familiar {
        public String nombre, parentesco;
        public double lat, lng;
        public Familiar(String nombre, double lat, double lng, String parentesco) {
            this.nombre = nombre;
            this.lat = lat;
            this.lng = lng;
            this.parentesco = parentesco;
        }
    }
}