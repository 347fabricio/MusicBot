package com.jagrosh.jmusicbot.stats;

import com.sedmelluq.discord.lavaplayer.track.AudioTrack;
import com.sedmelluq.discord.lavaplayer.track.AudioTrackInfo;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Thread-safe manager responsible for tracking, ranking, and persisting audio track play statistics.
 * <p>
 * This class records playback occurrences at both the guild and individual user levels, maintaining an in-memory
 * metadata catalog alongside play count maps. To minimize disk I/O overhead during active playback, updates are
 * buffered in memory and asynchronously flushed to {@code track-stats.json} using atomic file operations.
 * </p>
 *
 * <h2>Key Features:</h2>
 * <ul>
 * <li><b>Dual-Scope Tracking:</b> Aggregates play counts per guild and per user within each guild, enabling both
 * server-wide and personal top-track rankings.</li>
 * <li><b>Concurrent Access:</b> Backed by {@link ConcurrentHashMap} structures to allow lock-free reads and thread-safe
 * updates across audio player and command threads.</li>
 * <li><b>Throttled Atomic Persistence:</b> Uses a background daemon {@link ScheduledExecutorService} to periodically
 * flush dirty state via temporary file staging and {@link StandardCopyOption#ATOMIC_MOVE}, preventing data corruption
 * on unexpected shutdowns.</li>
 * <li><b>Metadata Deduplication:</b> Stores track details ({@link TrackMeta}) once in a central catalog keyed by URI
 * (or {@code title|author} fallback) rather than duplicating strings per play.</li>
 * </ul>
 */
public class TrackStatsManager
{
	private static final Logger LOG = LoggerFactory.getLogger(TrackStatsManager.class);
	private static final Path STATS_FILE = Paths.get("track-stats.json");
	private static final Path TEMP_FILE = Paths.get("track-stats.json.tmp");

	public record TrackMeta(String key, String title, String author, long durationMs) {
	}

	public record RankedTrack(TrackMeta meta, int count) {
	}

	private final Map<String, TrackMeta> catalog = new ConcurrentHashMap<>();
	private final Map<Long, Map<String, Integer>> serverCounts = new ConcurrentHashMap<>();
	private final Map<Long, Map<Long, Map<String, Integer>>> userCounts = new ConcurrentHashMap<>();

	private final ScheduledExecutorService writerExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
		Thread t = new Thread(r, "TrackStats-Writer");
		t.setDaemon(true);
		return t;
	});

	private volatile boolean dirty = false;

	public TrackStatsManager()
	{
		load();
		writerExecutor.scheduleWithFixedDelay(this::flushIfDirty, 30, 30, TimeUnit.SECONDS);
	}

	public void recordPlay(long guildId, long userId, AudioTrack track)
	{
		if (track == null || track.getInfo() == null)
			return;

		AudioTrackInfo info = track.getInfo();
		String key = (info.uri != null && !info.uri.isBlank()) ? info.uri : (info.title + "|" + info.author);

		String title = info.title;
		if (title == null || title.isBlank() || title.equalsIgnoreCase("Unknown title"))
		{
		    if (info.uri != null && !info.uri.isBlank())
		    {
		        String path = info.uri.replace('\\', '/');
		        int lastSlash = path.lastIndexOf('/');
		        String filename = (lastSlash >= 0) ? path.substring(lastSlash + 1) : path;
		        int lastDot = filename.lastIndexOf('.');
		        title = (lastDot > 0) ? filename.substring(0, lastDot) : filename;
		    }
		    else
		    {
		        title = "Unknown Title";
		    }
		}

		catalog.put(key, new TrackMeta(
		        key,
		        title,
		        (info.author != null && !info.author.isBlank() && !info.author.equalsIgnoreCase("Unknown artist"))
		                ? info.author
		                : "Unknown",
		        info.length));

		serverCounts.computeIfAbsent(guildId, k -> new ConcurrentHashMap<>()).merge(key, 1, Integer::sum);

		if (userId > 0)
		{
			userCounts.computeIfAbsent(guildId, k -> new ConcurrentHashMap<>())
					.computeIfAbsent(userId, u -> new ConcurrentHashMap<>()).merge(key, 1, Integer::sum);
		}

		dirty = true;
	}

	public List<RankedTrack> getServerTop(long guildId, int limit)
	{
		Map<String, Integer> counts = serverCounts.get(guildId);
		return getTopFromMap(counts, limit);
	}

	public List<RankedTrack> getUserTop(long guildId, long userId, int limit)
	{
		Map<Long, Map<String, Integer>> guildUsers = userCounts.get(guildId);
		if (guildUsers == null)
			return Collections.emptyList();
		return getTopFromMap(guildUsers.get(userId), limit);
	}

	public int getTotalGuildPlays(long guildId)
	{
		Map<String, Integer> counts = serverCounts.get(guildId);
		if (counts == null)
			return 0;
		return counts.values().stream().mapToInt(Integer::intValue).sum();
	}

	public int getTotalUserPlays(long guildId, long userId)
	{
		Map<Long, Map<String, Integer>> guildUsers = userCounts.get(guildId);
		if (guildUsers == null || !guildUsers.containsKey(userId))
			return 0;
		return guildUsers.get(userId).values().stream().mapToInt(Integer::intValue).sum();
	}

	private List<RankedTrack> getTopFromMap(Map<String, Integer> counts, int limit)
	{
		if (counts == null || counts.isEmpty())
			return Collections.emptyList();

		return counts.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(limit)
				.map(entry -> {
					TrackMeta meta = catalog.getOrDefault(entry.getKey(),
							new TrackMeta(entry.getKey(), entry.getKey(), "", 0));
					return new RankedTrack(meta, entry.getValue());
				}).toList();
	}

	public void shutdown()
	{
		flushIfDirty();
		writerExecutor.shutdown();
	}

	public synchronized void flushIfDirty()
	{
		if (!dirty)
			return;
		dirty = false;
		saveToDisk();
	}

	private void saveToDisk()
	{
		try
		{
			JSONObject root = new JSONObject();

			JSONObject tracksJson = new JSONObject();
			for (TrackMeta meta : catalog.values())
			{
				JSONObject item = new JSONObject();
				item.put("title", meta.title());
				item.put("author", meta.author());
				item.put("durationMs", meta.durationMs());
				tracksJson.put(meta.key(), item);
			}
			root.put("tracks", tracksJson);

			JSONObject guildsJson = new JSONObject();
			Set<Long> allGuilds = new HashSet<>();
			allGuilds.addAll(serverCounts.keySet());
			allGuilds.addAll(userCounts.keySet());

			for (Long guildId : allGuilds)
			{
				JSONObject gObj = new JSONObject();

				JSONObject sCountsJson = new JSONObject();
				Map<String, Integer> sMap = serverCounts.getOrDefault(guildId, Collections.emptyMap());
				sMap.forEach(sCountsJson::put);
				gObj.put("serverCounts", sCountsJson);

				JSONObject uCountsJson = new JSONObject();
				Map<Long, Map<String, Integer>> uMap = userCounts.getOrDefault(guildId, Collections.emptyMap());
				for (Map.Entry<Long, Map<String, Integer>> userEntry : uMap.entrySet())
				{
					JSONObject singleUserJson = new JSONObject();
					userEntry.getValue().forEach(singleUserJson::put);
					uCountsJson.put(String.valueOf(userEntry.getKey()), singleUserJson);
				}
				gObj.put("userCounts", uCountsJson);

				guildsJson.put(String.valueOf(guildId), gObj);
			}
			root.put("guilds", guildsJson);

			Files.writeString(TEMP_FILE, root.toString(2), StandardCharsets.UTF_8, StandardOpenOption.CREATE,
					StandardOpenOption.TRUNCATE_EXISTING);
			Files.move(TEMP_FILE, STATS_FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (Exception e)
		{
			dirty = true;
			LOG.error("Failed to save track-stats.json", e);
		}
	}

	private void load()
	{
		if (!Files.exists(STATS_FILE))
			return;

		try
		{
			String content = Files.readString(STATS_FILE, StandardCharsets.UTF_8);
			if (content.isBlank())
				return;

			JSONObject root = new JSONObject(content);

			JSONObject tracksJson = root.optJSONObject("tracks");
			if (tracksJson != null)
			{
				for (String key : tracksJson.keySet())
				{
					JSONObject item = tracksJson.getJSONObject(key);
					catalog.put(key, new TrackMeta(key, item.optString("title", key), item.optString("author", ""),
							item.optLong("durationMs", 0)));
				}
			}

			JSONObject guildsJson = root.optJSONObject("guilds");
			if (guildsJson != null)
			{
				for (String guildKey : guildsJson.keySet())
				{
					long guildId = Long.parseLong(guildKey);
					JSONObject gObj = guildsJson.getJSONObject(guildKey);

					JSONObject sCountsJson = gObj.optJSONObject("serverCounts");
					if (sCountsJson != null)
					{
						Map<String, Integer> sMap = new ConcurrentHashMap<>();
						for (String trackKey : sCountsJson.keySet())
							sMap.put(trackKey, sCountsJson.getInt(trackKey));
						serverCounts.put(guildId, sMap);
					}

					JSONObject uCountsJson = gObj.optJSONObject("userCounts");
					if (uCountsJson != null)
					{
						Map<Long, Map<String, Integer>> uMap = new ConcurrentHashMap<>();
						for (String userKey : uCountsJson.keySet())
						{
							long userId = Long.parseLong(userKey);
							JSONObject singleUserJson = uCountsJson.getJSONObject(userKey);
							Map<String, Integer> trackMap = new ConcurrentHashMap<>();
							for (String trackKey : singleUserJson.keySet())
								trackMap.put(trackKey, singleUserJson.getInt(trackKey));
							uMap.put(userId, trackMap);
						}
						userCounts.put(guildId, uMap);
					}
				}
			}
			LOG.info("Loaded statistics for {} tracks across {} guilds.", catalog.size(), serverCounts.size());
		} catch (IOException | RuntimeException e)
		{
			LOG.error("Failed to load track-stats.json; starting with empty statistics.", e);
		}
	}
}