package com.avinaya.meteortap

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/** Shows scores from the SQLite database; the list changes with the difficulty filter. */
class LeaderboardActivity : AppCompatActivity() {

    private lateinit var db: ScoreDatabase
    private lateinit var filterSpinner: Spinner
    private lateinit var emptyText: TextView
    private val adapter = ScoreAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_leaderboard)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        db = ScoreDatabase(this)
        filterSpinner = findViewById(R.id.filter_spinner)
        emptyText = findViewById(R.id.empty_text)

        val list = findViewById<RecyclerView>(R.id.score_list)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter

        if (savedInstanceState == null) {
            filterSpinner.setSelection(intent.getIntExtra(EXTRA_FILTER, 0).coerceIn(0, 3))
        }
        filterSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                refresh()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        refresh()
    }

    override fun onDestroy() {
        db.close()
        super.onDestroy()
    }

    private fun refresh() {
        val position = filterSpinner.selectedItemPosition
        val difficulty = if (position <= 0) null else position - 1
        val scores = db.topScores(difficulty)
        adapter.submit(scores)
        emptyText.visibility = if (scores.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_leaderboard, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_clear) {
            AlertDialog.Builder(this)
                .setTitle(R.string.clear_title)
                .setMessage(R.string.clear_message)
                .setPositiveButton(R.string.clear) { _, _ ->
                    db.clear()
                    refresh()
                    Toast.makeText(this, R.string.scores_cleared, Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton(R.string.no, null)
                .show()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private class ScoreAdapter : RecyclerView.Adapter<ScoreAdapter.Holder>() {
        private var items: List<ScoreEntry> = emptyList()

        fun submit(newItems: List<ScoreEntry>) {
            items = newItems
            notifyDataSetChanged()
        }

        class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val rank: TextView = view.findViewById(R.id.rank_text)
            val name: TextView = view.findViewById(R.id.name_text)
            val difficulty: TextView = view.findViewById(R.id.difficulty_text)
            val score: TextView = view.findViewById(R.id.score_value_text)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_score, parent, false)
            return Holder(view)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val entry = items[position]
            val context = holder.itemView.context
            val names = context.resources.getStringArray(R.array.difficulties)
            holder.rank.text = context.getString(R.string.rank_format, position + 1)
            holder.name.text = if (entry.cheated) "${entry.name} ★" else entry.name
            holder.difficulty.text = names.getOrElse(entry.difficulty) { "" }
            holder.score.text = entry.score.toString()
        }
    }

    companion object {
        /** 0 = all, 1 = Easy, 2 = Normal, 3 = Hard */
        const val EXTRA_FILTER = "extra_filter"
    }
}
