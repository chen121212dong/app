package com.yg.hello

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var count = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val tv = findViewById<TextView>(R.id.tvCount)
        findViewById<Button>(R.id.btnTap).setOnClickListener {
            count++
            tv.text = getString(R.string.tapped, count)
        }
    }
}
