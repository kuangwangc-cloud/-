package com.example.ckwapp.fragment

import android.content.Intent
import android.graphics.Color
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.MediaController
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.ckwapp.CkwVideoActivity
import com.example.qingyoucampus.R
import com.example.qingyoucampus.databinding.FragmentMediaCkwBinding
import java.io.IOException

/**
 * 青柚校园 · 影音 Fragment
 */
class CkwMediaFragment : Fragment() {

    private var _binding: FragmentMediaCkwBinding? = null
    private val binding get() = _binding!!

    private var mediaPlayer: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var currentTrackIndex = 0
    private var isPlaying = false

    private val trackAdapter = TrackAdapter { index -> switchToTrack(index) }
    private val videoAdapter = VideoAdapter { index -> onVideoClick(index) }

    private val trackList by lazy {
        listOf(
            TrackInfo(getString(R.string.track_title_1), "青柚FM · 音乐频道", "3:45", R.raw.track01, R.drawable.ic_media_music1),
            TrackInfo(getString(R.string.track_title_2), "青柚FM · 音乐频道", "4:12", R.raw.track02, R.drawable.ic_media_music2),
            TrackInfo("校园钢琴曲", "青柚FM · 轻音乐", "2:58", R.raw.track01, R.drawable.ic_media_music3),
            TrackInfo("午后时光", "青柚FM · 轻音乐", "3:20", R.raw.track02, R.drawable.ic_media_music4),
        )
    }

    private val videoList = listOf(
        VideoInfo("Sintel · 预告片", "Blender开源动画电影", "00:52",
            "https://media.w3.org/2010/05/sintel/trailer.mp4", R.drawable.ic_media_music1),
        VideoInfo("Big Buck Bunny", "经典3D动画短片", "00:10",
            "https://www.w3schools.com/html/mov_bbb.mp4", R.drawable.ic_media_music2),
        VideoInfo("Flower · 花开", "大自然花朵绽放延时摄影", "00:05",
            "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4", R.drawable.ic_media_music3),
        VideoInfo("Sample · 测试视频", "标准MP4测试视频样本", "00:05",
            "https://filesamples.com/samples/video/mp4/sample_640x360.mp4", R.drawable.ic_media_music4),
    )

    private val progressRunnable = object : Runnable {
        override fun run() {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) {
                    val total = mp.duration
                    if (total > 0) {
                        binding.sbProgress.max = total
                        binding.sbProgress.progress = mp.currentPosition
                        binding.tvProgress.text = formatTime(mp.currentPosition / 1000)
                        binding.tvDuration.text = formatTime(total / 1000)
                    }
                    handler.postDelayed(this, 300)
                }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMediaCkwBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.rvTrackList.layoutManager = LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false)
        binding.rvTrackList.adapter = trackAdapter
        binding.tvTrackCount.text = getString(R.string.format_track_count, trackList.size)

        binding.rvVideoList.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvVideoList.adapter = videoAdapter
        binding.tvVideoCount.text = getString(R.string.format_video_count, videoList.size)

        setupInlineVideo()

        setupPlayerControls()
        updateTrackUI()

        prepareTrack(currentTrackIndex, autoPlay = false)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        handler.removeCallbacks(progressRunnable)
        releasePlayer()
        binding.vvInline.stopPlayback()
        _binding = null
    }

    private fun setupPlayerControls() {
        binding.sbProgress.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar?, pos: Int, fromUser: Boolean) {
                if (fromUser) {
                    mediaPlayer?.seekTo(pos)
                    binding.tvProgress.text = formatTime(pos / 1000)
                }
            }
            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) {}
        })

        binding.btnPlay.setOnClickListener { togglePlay() }

        binding.btnPrev.setOnClickListener {
            if (currentTrackIndex > 0) {
                currentTrackIndex--
                playCurrentTrack()
            } else {
                Toast.makeText(requireContext(), R.string.msg_first_track, Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnNext.setOnClickListener {
            currentTrackIndex = (currentTrackIndex + 1) % trackList.size
            playCurrentTrack()
        }

        binding.tvTitle.setOnClickListener {
            currentTrackIndex = (currentTrackIndex + 1) % trackList.size
            playCurrentTrack()
            Toast.makeText(requireContext(),
                getString(R.string.msg_switch_track, trackList[currentTrackIndex].title),
                Toast.LENGTH_SHORT).show()
        }

        binding.btnVideo.setOnClickListener {
            startActivity(Intent(requireContext(), CkwVideoActivity::class.java))
        }
    }

    private fun prepareTrack(index: Int, autoPlay: Boolean = true) {
        releasePlayer()
        val player = MediaPlayer()
        mediaPlayer = player
        try {
            val afd = resources.openRawResourceFd(trackList[index].resId)
            player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            player.prepareAsync()
        } catch (e: IOException) {
            Toast.makeText(requireContext(), R.string.msg_audio_load_fail, Toast.LENGTH_SHORT).show()
            e.printStackTrace()
            return
        }

        player.setOnPreparedListener { mp ->
            if (autoPlay) {
                this@CkwMediaFragment.isPlaying = true
                mp.start()
                handler.post(progressRunnable)
                binding.tvStatus.text = getString(R.string.status_playing)
            } else {
                this@CkwMediaFragment.isPlaying = false
                binding.tvStatus.text = getString(R.string.status_click_to_play)
            }
            updatePlayButton()
            binding.sbProgress.max = mp.duration
            binding.tvDuration.text = formatTime(mp.duration / 1000)
            trackAdapter.notifyDataSetChanged()
        }

        player.setOnCompletionListener {
            binding.sbProgress.progress = 0
            binding.tvProgress.text = getString(R.string.time_zero)
            currentTrackIndex = (currentTrackIndex + 1) % trackList.size
            playCurrentTrack()
            Toast.makeText(requireContext(),
                getString(R.string.msg_next_track, trackList[currentTrackIndex].title),
                Toast.LENGTH_SHORT).show()
        }

        player.setOnErrorListener { _, what, extra ->
            Toast.makeText(requireContext(),
                getString(R.string.msg_play_error, what, extra), Toast.LENGTH_SHORT).show()
            binding.tvStatus.text = getString(R.string.status_error)
            this@CkwMediaFragment.isPlaying = false
            updatePlayButton()
            true
        }
    }

    private fun switchToTrack(index: Int) {
        if (index == currentTrackIndex) return
        currentTrackIndex = index
        playCurrentTrack()
    }

    private fun playCurrentTrack() {
        releasePlayer()
        updateTrackUI()
        prepareTrack(currentTrackIndex)
        trackAdapter.notifyDataSetChanged()
    }

    private fun togglePlay() {
        mediaPlayer?.let { mp ->
            if (mp.isPlaying) {
                mp.pause()
                this@CkwMediaFragment.isPlaying = false
                handler.removeCallbacks(progressRunnable)
                binding.tvStatus.text = getString(R.string.status_paused)
            } else {
                mp.start()
                this@CkwMediaFragment.isPlaying = true
                handler.post(progressRunnable)
                binding.tvStatus.text = getString(R.string.status_playing)
            }
            updatePlayButton()
        } ?: run {
            prepareTrack(currentTrackIndex)
        }
    }

    private fun releasePlayer() {
        handler.removeCallbacks(progressRunnable)
        mediaPlayer?.apply { if (isPlaying) stop(); release() }
        mediaPlayer = null
        this@CkwMediaFragment.isPlaying = false
        binding.sbProgress.progress = 0
        binding.tvProgress.text = getString(R.string.time_zero)
    }

    private fun updateTrackUI() {
        val track = trackList[currentTrackIndex]
        binding.tvTitle.text = track.title
        binding.tvArtist.text = track.artist
        binding.tvTrackIndex.text = getString(R.string.format_track_index, currentTrackIndex + 1, trackList.size)
        binding.tvStatus.text = getString(R.string.status_click_to_play)
        if (track.coverResId != null) {
            binding.ivAlbum.setImageResource(track.coverResId)
        }
    }

    private fun updatePlayButton() {
        val playing = this@CkwMediaFragment.isPlaying
        binding.btnPlay.setImageResource(if (playing) R.drawable.ic_notify_pause else R.drawable.ic_notify_play)
    }

    private fun formatTime(seconds: Int): String {
        val min = seconds / 60; val sec = seconds % 60
        return "%02d:%02d".format(min, sec)
    }

    private var currentVideoIndex = -1
    private var isVideoPrepared = false

    private fun setupInlineVideo() {
        val mc = MediaController(requireContext())
        mc.setAnchorView(binding.cardVideoPlayer)
        binding.vvInline.setMediaController(mc)

        binding.vvInline.setOnPreparedListener {
            isVideoPrepared = true
            binding.pbVideoLoading.visibility = View.GONE
            binding.ivVideoPlayOverlay.visibility = View.GONE
            binding.vvInline.start()
        }

        binding.vvInline.setOnCompletionListener {
            val next = (currentVideoIndex + 1) % videoList.size
            playInlineVideo(next)
        }

        binding.vvInline.setOnErrorListener { _, what, extra ->
            isVideoPrepared = false
            binding.pbVideoLoading.visibility = View.GONE
            binding.ivVideoPlayOverlay.visibility = View.VISIBLE
            Toast.makeText(requireContext(), "视频加载失败", Toast.LENGTH_SHORT).show()
            true
        }

        binding.ivVideoPlayOverlay.setOnClickListener {
            if (isVideoPrepared && !binding.vvInline.isPlaying) {
                binding.vvInline.start()
                binding.ivVideoPlayOverlay.visibility = View.GONE
            } else if (currentVideoIndex < 0) {
                playInlineVideo(0)
            } else {
                playInlineVideo(currentVideoIndex)
            }
        }
    }

    private fun playInlineVideo(index: Int) {
        if (index < 0 || index >= videoList.size) return
        currentVideoIndex = index
        isVideoPrepared = false
        val video = videoList[index]

        binding.tvVideoNowTitle.text = video.title
        binding.pbVideoLoading.visibility = View.VISIBLE
        binding.ivVideoPlayOverlay.visibility = View.GONE

        binding.vvInline.stopPlayback()
        binding.vvInline.setVideoURI(Uri.parse(video.url))
        binding.vvInline.requestFocus()
    }

    private fun onVideoClick(index: Int) {
        playInlineVideo(index)
        Toast.makeText(requireContext(), "正在播放：${videoList[index].title}", Toast.LENGTH_SHORT).show()
    }

    private inner class TrackAdapter(
        private val onItemClick: (Int) -> Unit
    ) : RecyclerView.Adapter<TrackAdapter.TrackHolder>() {

        override fun getItemCount(): Int = trackList.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TrackHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_media_track_ckw, parent, false)
            return TrackHolder(view)
        }

        override fun onBindViewHolder(holder: TrackHolder, position: Int) {
            holder.bind(trackList[position], position == currentTrackIndex)
        }

        inner class TrackHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val ivCover: ImageView = itemView.findViewById(R.id.iv_track_cover)
            private val tvName: TextView = itemView.findViewById(R.id.tv_track_name)
            private val tvAuthor: TextView = itemView.findViewById(R.id.tv_track_author)
            private val tvDuration: TextView = itemView.findViewById(R.id.tv_track_duration)

            fun bind(track: TrackInfo, isActive: Boolean) {
                tvName.text = track.title
                tvAuthor.text = track.artist
                tvDuration.text = track.duration

                if (track.coverResId != null) {
                    ivCover.setImageResource(track.coverResId)
                }

                val card = itemView as? com.google.android.material.card.MaterialCardView
                card?.apply {
                    strokeWidth = if (isActive) 2.dpToPx() else (0.5f * resources.displayMetrics.density).toInt()
                    strokeColor = if (isActive) Color.parseColor("#48BB78") else Color.parseColor("#E8E8E8")
                    cardElevation = if (isActive) 4.dpToPx().toFloat() else 1.dpToPx().toFloat()
                }

                tvName.setTextColor(if (isActive) Color.parseColor("#48BB78") else Color.parseColor("#1A1A1A"))

                itemView.setOnClickListener { onItemClick(position) }
            }

            private fun Int.dpToPx(): Int = (this * resources.displayMetrics.density).toInt()
        }
    }

    private inner class VideoAdapter(
        private val onItemClick: (Int) -> Unit
    ) : RecyclerView.Adapter<VideoAdapter.VideoHolder>() {

        override fun getItemCount(): Int = videoList.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VideoHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_media_video_ckw, parent, false)
            return VideoHolder(view)
        }

        override fun onBindViewHolder(holder: VideoHolder, position: Int) {
            holder.bind(videoList[position])
        }

        inner class VideoHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val ivCover: ImageView = itemView.findViewById(R.id.iv_video_cover)
            private val tvTitle: TextView = itemView.findViewById(R.id.tv_video_title)
            private val tvViews: TextView = itemView.findViewById(R.id.tv_video_views)
            private val tvDuration: TextView = itemView.findViewById(R.id.tv_video_duration)

            fun bind(video: VideoInfo) {
                tvTitle.text = video.title
                tvViews.text = video.views
                tvDuration.text = video.duration

                if (video.coverResId != null) {
                    ivCover.setImageResource(video.coverResId)
                } else {
                    ivCover.setBackgroundColor(
                        when (position % 4) {
                            0 -> Color.parseColor("#E6FFED")
                            1 -> Color.parseColor("#E8F5FF")
                            2 -> Color.parseColor("#FFF3E6")
                            3 -> Color.parseColor("#F5F5F5")
                            else -> Color.parseColor("#F0F4F0")
                        }
                    )
                }
                itemView.isClickable = true
                itemView.isFocusable = true
                itemView.setOnClickListener { onItemClick(position) }
            }
        }
    }

    data class TrackInfo(
        val title: String,
        val artist: String,
        val duration: String,
        val resId: Int,
        val coverResId: Int? = null
    )

    data class VideoInfo(
        val title: String,
        val views: String,
        val duration: String,
        val url: String,
        val coverResId: Int? = null
    )
}
