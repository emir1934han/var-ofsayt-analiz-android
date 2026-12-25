package com.example.matchanalyzer

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.matchanalyzer.data.VarDatabaseHelper

class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var tvTotalSaved: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        tvTotalSaved = view.findViewById(R.id.tvTotalSaved)

        view.findViewById<View>(R.id.btnGame).setOnClickListener {
            startActivity(Intent(requireContext(), AnalyzeActivity::class.java).putExtra("game_mode", true))
        }
        view.findViewById<View>(R.id.btnAnalyze).setOnClickListener {
            startActivity(Intent(requireContext(), AnalyzeActivity::class.java))
        }
        view.findViewById<View>(R.id.btnHistory).setOnClickListener {
            startActivity(Intent(requireContext(), HistoryActivity::class.java))
        }
        view.findViewById<View>(R.id.btnReadQr).setOnClickListener {
            startActivity(Intent(requireContext(), QRReadActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        tvTotalSaved.text = "${VarDatabaseHelper(requireContext()).getCount()}"
    }
}