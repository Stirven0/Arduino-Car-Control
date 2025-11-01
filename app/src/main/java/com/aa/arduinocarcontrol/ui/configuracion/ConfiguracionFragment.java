package com.aa.arduinocarcontrol.ui.configuracion;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.aa.arduinocarcontrol.databinding.FragmetConfiguracionBinding;
public class ConfiguracionFragment extends Fragment {
    
    private FragmetConfiguracionBinding bindig;
    
    @Override
    public android.view.View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        bindig = FragmetConfiguracionBinding.inflate(inflater, container, false);
        View root = bindig.getRoot();
        
        return root;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        bindig = null;
    }
}
