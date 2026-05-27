package com.example.gpstrackerapp;

import android.Manifest;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

public class TrackerActivity extends AppCompatActivity {

    private MapView mapView;
    private Marker positionMarker;
    private GeoPoint dernierePosition;

    private TextView tvLat, tvLng, tvAccDetail;
    private TextView tvPrecision, tvProvider, tvZoom, badgeLive;

    private static final int CODE_PERMISSION = 77;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // OSMDroid exige un user-agent
        Configuration.getInstance().setUserAgentValue(getPackageName());

        setContentView(R.layout.activity_tracker);

        // Lier les vues
        mapView     = findViewById(R.id.osmMap);
        tvLat       = findViewById(R.id.tvLat);
        tvLng       = findViewById(R.id.tvLng);
        tvAccDetail = findViewById(R.id.tvAccDetail);
        tvPrecision = findViewById(R.id.tvPrecision);
        tvProvider  = findViewById(R.id.tvProvider);
        tvZoom      = findViewById(R.id.tvZoom);
        badgeLive   = findViewById(R.id.badgeLive);

        // Initialiser la carte
        initialiserCarte();

        // Bouton centrer
        Button btnCenter = findViewById(R.id.btnCenter);
        btnCenter.setOnClickListener(v -> centrerSurPosition());

        // Bouton partager
        Button btnShare = findViewById(R.id.btnShare);
        btnShare.setOnClickListener(v -> partagerPosition());

        // Démarrer le suivi
        demarrerSuivi();
    }

    // ── Initialisation de la carte ─────────────────
    private void initialiserCarte() {
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(6.0);
        mapView.getController().setCenter(new GeoPoint(31.5, -7.0));
        mettreAJourZoom();
    }

    // ── Lancer le suivi GPS/réseau ─────────────────
    private void demarrerSuivi() {
        LocationManager gpsManager =
                (LocationManager) getSystemService(LOCATION_SERVICE);

        boolean permOk =
                ActivityCompat.checkSelfPermission(this,
                        Manifest.permission.ACCESS_FINE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED;

        if (permOk) {
            // Réseau : rapide, marche en intérieur
            gpsManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    2000, 0, ecouteurPosition);

            // GPS : précis, pour l'extérieur
            gpsManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    2000, 0, ecouteurPosition);
        } else {
            // Demander la permission à l'utilisateur
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    CODE_PERMISSION);
        }
    }

    // ── Listener de position ───────────────────────
    private final LocationListener ecouteurPosition = new LocationListener() {

        @Override
        public void onLocationChanged(Location loc) {
            double lat = loc.getLatitude();
            double lng = loc.getLongitude();
            float  acc = loc.getAccuracy();
            String fournisseur = loc.getProvider();

            dernierePosition = new GeoPoint(lat, lng);

            // Mettre à jour les stats
            tvPrecision.setText("±" + (int) acc + " m");
            tvProvider.setText(fournisseur != null
                    ? fournisseur.toUpperCase() : "GPS");
            mettreAJourZoom();

            // Mettre à jour la carte de coordonnées
            tvLat.setText(String.format("%.5f° N", lat));
            tvLng.setText(String.format("%.5f° W", Math.abs(lng)));
            tvAccDetail.setText("±" + (int) acc + " m · " + fournisseur);

            // Badge LIVE
            badgeLive.setText("LIVE");
            badgeLive.setTextColor(0xFF16A34A);
            badgeLive.setBackgroundResource(R.drawable.badge_live);

            // Déplacer le marker
            rafraichirMarker(dernierePosition);

            // Centrer automatiquement
            mapView.getController().animateTo(dernierePosition);
        }

        @Override
        public void onProviderDisabled(String provider) {
            // GPS coupé → boîte de dialogue
            afficherDialogGps();
        }

        @Override public void onProviderEnabled(String p) { }
        @Override public void onStatusChanged(String p, int s, Bundle e) { }
    };

    // ── Créer ou déplacer le marker ────────────────
    private void rafraichirMarker(GeoPoint point) {
        if (positionMarker == null) {
            positionMarker = new Marker(mapView);
            positionMarker.setTitle("Ma position");
            positionMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            mapView.getOverlays().add(positionMarker);
        }
        positionMarker.setPosition(point);
        mapView.invalidate();
    }

    // ── Centrer sur la dernière position ──────────
    private void centrerSurPosition() {
        if (dernierePosition != null) {
            mapView.getController().animateTo(dernierePosition);
            mapView.getController().setZoom(17.0);
            mettreAJourZoom();
        } else {
            Toast.makeText(this,
                    "Position pas encore disponible",
                    Toast.LENGTH_SHORT).show();
        }
    }

    // ── Partager les coordonnées ───────────────────
    private void partagerPosition() {
        if (dernierePosition != null) {
            String texte = "Ma position GPS :\n"
                    + tvLat.getText() + "\n"
                    + tvLng.getText();
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TEXT, texte);
            startActivity(Intent.createChooser(intent, "Partager via"));
        } else {
            Toast.makeText(this,
                    "Aucune position à partager",
                    Toast.LENGTH_SHORT).show();
        }
    }

    // ── Mettre à jour l'affichage du zoom ─────────
    private void mettreAJourZoom() {
        int z = (int) mapView.getZoomLevelDouble();
        tvZoom.setText(z + "×");
    }

    // ── Dialog GPS désactivé ──────────────────────
    private void afficherDialogGps() {
        new AlertDialog.Builder(this)
                .setTitle("GPS désactivé")
                .setMessage("La localisation est désactivée. Voulez-vous l'activer ?")
                .setCancelable(false)
                .setPositiveButton("Activer", (dialog, id) ->
                        startActivity(new Intent(
                                android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)))
                .setNegativeButton("Plus tard",
                        (dialog, id) -> dialog.cancel())
                .show();
    }

    // ── Résultat de la demande de permission ──────
    @Override
    public void onRequestPermissionsResult(int code,
                                           String[] perms,
                                           int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == CODE_PERMISSION) {
            if (results.length > 0
                    && results[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this,
                        "Permission accordée", Toast.LENGTH_SHORT).show();
                demarrerSuivi();
            } else {
                Toast.makeText(this,
                        "Permission refusée — GPS inactif",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    // ── Cycle de vie OSMDroid ─────────────────────
    @Override protected void onResume() { super.onResume(); mapView.onResume(); }
    @Override protected void onPause()  { super.onPause();  mapView.onPause();  }
}