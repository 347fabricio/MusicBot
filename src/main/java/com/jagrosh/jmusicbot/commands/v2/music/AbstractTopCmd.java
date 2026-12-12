package com.jagrosh.jmusicbot.commands.v2.music;

import com.jagrosh.jdautilities.command.CommandEvent;
import com.jagrosh.jdautilities.command.SlashCommand;
import com.jagrosh.jdautilities.command.SlashCommandEvent;
import com.jagrosh.jmusicbot.Bot;
import com.jagrosh.jmusicbot.stats.TrackStatsManager.RankedTrack;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.interactions.InteractionContextType;

import java.awt.Color;
import java.util.List;

/**
 * Base abstraction for slash and prefix commands that display ranked audio track playback statistics.
 * <p>
 * This class enforces guild-only execution via {@link InteractionContextType#GUILD} and centralizes
 * the formatting logic used to build consistent Discord {@link MessageEmbed} leaderboards across
 * server-wide and user-specific ranking commands.
 * </p>
 *
 * <h2>Key Features:</h2>
 * <ul>
 *   <li><b>Unified Leaderboard Rendering:</b> Builds standardized ranking embeds with medal badges
 *       for the top three entries, clickable track hyperlinks when a URI is available, and total
 *       play count footers.</li>
 *   <li><b>Title Normalization &amp; Truncation:</b> Strips common video/audio noise tags (such as
 *       {@code (Official Video)} or {@code [Lyrics]}) and truncates long titles at word boundaries
 *       ({@value #MAX_TITLE_CHARS} characters) to preserve clean mobile and desktop formatting.</li>
 *   <li><b>Markdown Sanitization:</b> Escapes bracket characters in track titles to prevent malformed
 *       Discord Markdown links.</li>
 *   <li><b>Author &amp; Header Customization:</b> Supports optional user attribution via
 *       {@link EmbedBuilder#setAuthor} and contextual description headers for personalized rankings.</li>
 * </ul>
 */
public abstract class AbstractTopCmd extends SlashCommand
{
	protected static final int DEFAULT_LIMIT = 10;
	private static final int MAX_TITLE_CHARS = 72;
	protected final Bot bot;

	protected AbstractTopCmd(Bot bot)
	{

		this.bot = bot;
		this.contexts = new InteractionContextType[] { InteractionContextType.GUILD };
	}

	protected MessageEmbed buildRankingEmbed(String title, User author, String header, Color color,
			List<RankedTrack> ranking, int totalPlays, String emptyMessage)
	{
		EmbedBuilder eb = new EmbedBuilder().setTitle(title).setColor(color);

		if (author != null)
		{
			eb.setAuthor(author.getEffectiveName(), "https://discord.com/users/" + author.getId(),
					author.getEffectiveAvatarUrl());
		}

		StringBuilder description = new StringBuilder();
		if (header != null && !header.isBlank())
		{
			description.append(header).append("\n\n");
		}

		if (ranking.isEmpty())
		{
			description.append(emptyMessage);
			eb.setDescription(emptyMessage);
			return eb.build();
		}

		for (int i = 0; i < ranking.size(); i++)
		{
			RankedTrack entry = ranking.get(i);
			String medal = switch (i) {
			case 0 -> "🥇";
			case 1 -> "🥈";
			case 2 -> "🥉";
			default -> "`#" + (i + 1) + "`";
			};

			String trackTitle = formatTrackTitle(entry.meta().title(), MAX_TITLE_CHARS);
			String key = entry.meta().key();
			String formattedName = key.startsWith("http") ? "[" + escapeMarkdown(trackTitle) + "](" + key + ")"
					: "**" + escapeMarkdown(trackTitle) + "**";

			description.append(medal).append(" ").append(formattedName).append(" — **").append(entry.count())
					.append(entry.count() == 1 ? " play" : " plays").append("**\n");
		}

		eb.setDescription(description.toString());
		eb.setFooter("Total plays recorded: " + totalPlays);
		return eb.build();
	}

	private String formatTrackTitle(String title, int maxChars)
	{
		if (title == null || title.isBlank())
			return "";

		String cleaned = title.replaceAll(
				"(?i)\\s*[\\(\\[](official\\s*(music\\s*)?video|music\\s*video|lyrics?|audio|video|hd|4k|mv|visualizer|slowed|remastered)\\b[^\\)\\]]*[\\)\\]]",
				"").trim();

		if (cleaned.length() <= maxChars)
			return cleaned;

		int lastSpace = cleaned.lastIndexOf(' ', maxChars);
		int cutIndex = (lastSpace > maxChars / 2) ? lastSpace : maxChars;

		return cleaned.substring(0, cutIndex).trim() + "...";
	}

	private String escapeMarkdown(String text)
	{
		return text.replace("[", "\\[").replace("]", "\\]");
	}

	@Override
	protected void execute(SlashCommandEvent event)
	{
	}

	@Override
	protected void execute(CommandEvent event)
	{
	}
}