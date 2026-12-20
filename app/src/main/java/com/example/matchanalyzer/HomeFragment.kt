package com.example.matchanalyzer

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import androidx.fragment.app.Fragment

class HomeFragment : Fragment(R.layout.fragment_home) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val btnAnalyze = view.findViewById<Button>(R.id.btnAnalyze)
        val btnHistory = view.findViewById<Button>(R.id.btnHistory)
        val btnReadQr = view.findViewById<Button>(R.id.btnReadQr)

        btnAnalyze.setOnClickListener {
            startActivity(Intent(requireContext(), AnalyzeActivity::class.java))
        }

        btnHistory.setOnClickListener {
            startActivity(Intent(requireContext(), HistoryActivity::class.java))
        }

        btnReadQr.setOnClickListener {
            startActivity(Intent(requireContext(), QRReadActivity::class.java))
        }
    }
}