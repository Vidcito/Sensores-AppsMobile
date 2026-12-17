package com.example.sensores

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController

class SelectionFragment : Fragment(R.layout.fragment_selection) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<View>(R.id.cardA).setOnClickListener {
            findNavController().navigate(R.id.action_selection_to_fall)
        }
        view.findViewById<View>(R.id.cardB).setOnClickListener {
            findNavController().navigate(R.id.action_selection_to_power)
        }
        view.findViewById<View>(R.id.cardC).setOnClickListener {
            findNavController().navigate(R.id.action_selection_to_maze)
        }

        // Entrada escalonada de las tarjetas
        listOf(R.id.cardA, R.id.cardB, R.id.cardC).forEachIndexed { i, id ->
            view.findViewById<View>(id).apply {
                alpha = 0f
                translationY = 60f
                animate().alpha(1f).translationY(0f)
                    .setStartDelay(i * 120L).setDuration(350).start()
            }
        }
    }
}