package com.example.oraxapp

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val tvWelcome = findViewById<TextView>(R.id.tvWelcome)
        val tvDbStatus = findViewById<TextView>(R.id.tvDbStatus)

        val database = FirebaseDatabase.getInstance()
        val statusRef = database.getReference("status")

        statusRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val value = snapshot.getValue(String::class.java)
                if (value != null) {
                    tvDbStatus.text = value
                }
            }

            override fun onCancelled(error: DatabaseError) {
                tvDbStatus.text = "Database error: ${error.message}"
            }
        })
    }
}
