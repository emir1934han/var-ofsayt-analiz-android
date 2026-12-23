package com.example.matchanalyzer

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.matchanalyzer.data.MatchDatabaseHelper

class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var tvTotalSaved: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvTotalSaved = view.findViewById(R.id.tvTotalSaved)

        view.findViewById<Button>(R.id.btnGame).setOnClickListener {
            val intent = Intent(requireContext(), AnalyzeActivity::class.java)
            intent.putExtra("game_mode", true)
            startActivity(intent)
        }

        view.findViewById<Button>(R.id.btnAnalyze).setOnClickListener {
            startActivity(Intent(requireContext(), AnalyzeActivity::class.java))
        }

        view.findViewById<Button>(R.id.btnHistory).setOnClickListener {
            startActivity(Intent(requireContext(), HistoryActivity::class.java))
        }

        view.findViewById<Button>(R.id.btnReadQr).setOnClickListener {
            startActivity(Intent(requireContext(), QRReadActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        val count = MatchDatabaseHelper(requireContext()).getCount()
        tvTotalSaved.text = "Kayıtlı Pozisyon: $count"
    }
}