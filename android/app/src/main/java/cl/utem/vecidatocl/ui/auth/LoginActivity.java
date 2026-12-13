package cl.utem.vecidatocl.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import cl.utem.vecidatocl.BuildConfig;
import cl.utem.vecidatocl.R;
import cl.utem.vecidatocl.data.model.LoginRequest;
import cl.utem.vecidatocl.data.model.LoginResponse;
import cl.utem.vecidatocl.data.network.ApiClient;
import cl.utem.vecidatocl.data.network.ApiErrorParser;
import cl.utem.vecidatocl.data.session.SessionManager;
import cl.utem.vecidatocl.databinding.ActivityLoginBinding;
import cl.utem.vecidatocl.mock.MockApiService;
import cl.utem.vecidatocl.ui.prestadores.CatalogoActivity;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Bloque A1 (Carril 2 — Walter Olarte):
 * Autentica mediante POST /v1/auth/login (o MockApiService si USE_MOCK = true),
 * guarda el JWT y rol en SessionManager y navega a CatalogoActivity.
 */
public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);

        if (sessionManager.isLoggedIn()) {
            goToCatalogo();
            return;
        }

        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.tvModoConexion.setText(BuildConfig.USE_MOCK
                ? getString(R.string.login_mode_mock)
                : getString(R.string.login_mode_api));

        // Precarga Cliente A en modo demo para agilizar el flujo (el usuario puede cambiarlo)
        binding.etEmail.setText(MockApiService.CLIENTE_A_EMAIL);
        binding.etPassword.setText(MockApiService.DEMO_PASSWORD);

        binding.btnDemoClienteA.setOnClickListener(v -> {
            binding.etEmail.setText(MockApiService.CLIENTE_A_EMAIL);
            binding.etPassword.setText(MockApiService.DEMO_PASSWORD);
            hideError();
        });

        binding.btnDemoPrestadorB.setOnClickListener(v -> {
            binding.etEmail.setText(MockApiService.PRESTADOR_B_EMAIL);
            binding.etPassword.setText(MockApiService.DEMO_PASSWORD);
            hideError();
        });

        binding.btnIniciarSesion.setOnClickListener(v -> attemptLogin());
    }

    private void attemptLogin() {
        hideError();
        binding.tilEmail.setError(null);
        binding.tilPassword.setError(null);

        String email = binding.etEmail.getText() != null
                ? binding.etEmail.getText().toString().trim()
                : "";
        String password = binding.etPassword.getText() != null
                ? binding.etPassword.getText().toString()
                : "";

        if (TextUtils.isEmpty(email) || !email.contains("@")) {
            binding.tilEmail.setError("Ingresa un correo electrónico válido.");
            return;
        }
        if (TextUtils.isEmpty(password)) {
            binding.tilPassword.setError("Ingresa tu contraseña.");
            return;
        }

        setLoading(true);
        LoginRequest request = new LoginRequest(email, password);
        ApiClient.getApi(this).login(request).enqueue(new Callback<LoginResponse>() {
            @Override
            public void onResponse(@NonNull Call<LoginResponse> call, @NonNull Response<LoginResponse> response) {
                setLoading(false);
                if (response.isSuccessful() && response.body() != null) {
                    sessionManager.saveSession(response.body());
                    goToCatalogo();
                } else {
                    showError(ApiErrorParser.parseMessage(response, "No fue posible iniciar sesión."));
                }
            }

            @Override
            public void onFailure(@NonNull Call<LoginResponse> call, @NonNull Throwable t) {
                setLoading(false);
                showError("Error de conexión con el servidor: " + t.getLocalizedMessage());
            }
        });
    }

    private void setLoading(boolean loading) {
        binding.btnIniciarSesion.setEnabled(!loading);
        binding.pbLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void showError(String message) {
        binding.tvLoginError.setText(message);
        binding.tvLoginError.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        binding.tvLoginError.setVisibility(View.GONE);
    }

    private void goToCatalogo() {
        Intent intent = new Intent(this, CatalogoActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
