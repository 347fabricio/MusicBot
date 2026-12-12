package com.jagrosh.jmusicbot.commands.v2.music;

import com.jagrosh.jdautilities.command.CommandEvent;
import com.jagrosh.jdautilities.command.SlashCommandEvent;
import com.jagrosh.jmusicbot.Bot;
import com.jagrosh.jmusicbot.stats.TrackStatsManager;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.MessageEmbed;

/**
 * Command that displays the most played audio tracks across the current Discord guild.
 * <p>
 * Supports slash command ({@code /top}). Queries {@link TrackStatsManager} for the guild's top-ranked
 * tracks (up to {@value AbstractTopCmd#DEFAULT_LIMIT} entries) and cumulative play count, rendering
 * the results in a formatted {@link MessageEmbed} colored with the bot's primary role color.
 * </p>
 *
 * <h2>Key Feature:</h2>
 * <ul>
 *   <li><b>Server-Wide Aggregation:</b> Retrieves overall playback rankings and total recorded plays
 *       for the executing {@link Guild}.</li>
 * </ul>
 */
public class TopCmd extends AbstractTopCmd
{
	public TopCmd(Bot bot)
	{
		super(bot);
		this.name = "top";
		this.help = "shows the server's most played tracks";
		this.aliases = new String[] { "wrapped", "servertop" };
	}

	@Override
	protected void execute(SlashCommandEvent event)
	{
		event.replyEmbeds(createEmbed(event.getGuild())).queue();
	}

	@Override
	public void execute(CommandEvent event)
	{
		event.reply(createEmbed(event.getGuild()));
	}

	private MessageEmbed createEmbed(Guild guild)
	{
		TrackStatsManager stats = bot.getTrackStatsManager();
		long guildId = guild.getIdLong();
		return buildRankingEmbed("🏆 Top Tracks — " + guild.getName(), null, null,
				guild.getSelfMember().getColors().getPrimary(), stats.getServerTop(guildId, DEFAULT_LIMIT),
				stats.getTotalGuildPlays(guildId), "No tracks have been played on this server yet.");
	}
}