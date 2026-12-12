package com.jagrosh.jmusicbot.commands.v2.music;

import com.jagrosh.jdautilities.command.CommandEvent;
import com.jagrosh.jdautilities.command.SlashCommandEvent;
import com.jagrosh.jmusicbot.Bot;
import com.jagrosh.jmusicbot.stats.TrackStatsManager;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;

/**
 * Command that displays a user's personal ranking of most requested audio tracks within the current Discord guild.
 * <p>
 * Supports slash command ({@code /mytop}). Queries {@link TrackStatsManager} for the invoking user's top-ranked tracks (up to
 * {@value AbstractTopCmd#DEFAULT_LIMIT} entries) and personal play total, rendering a personalized
 * {@link MessageEmbed} with the user's profile attribution and mention.
 * </p>
 *
 * <h2>Key Features:</h2>
 * <ul>
 *   <li><b>User-Scoped Aggregation:</b> Retrieves individual playback rankings and total recorded plays
 *       scoped to the invoking {@link User} within the executing {@link Guild}.</li>
 *   <li><b>Personalized Presentation:</b> Displays the user's effective name, avatar, clickable profile link,
 *       and mention header alongside their personal track leaderboard.</li>
 * </ul>
 */
public class MyTopCmd extends AbstractTopCmd
{
	public MyTopCmd(Bot bot)
	{
		super(bot);
		this.name = "mytop";
		this.help = "shows your personal ranking of most requested tracks on this server";
		this.aliases = new String[] { "mywrapped" };
	}

	@Override
	protected void execute(SlashCommandEvent event)
	{
		event.replyEmbeds(createEmbed(event.getGuild(), event.getUser())).queue();
	}

	@Override
	public void execute(CommandEvent event)
	{
		event.reply(createEmbed(event.getGuild(), event.getAuthor()));
	}

	private MessageEmbed createEmbed(Guild guild, User user)
	{
		TrackStatsManager stats = bot.getTrackStatsManager();
		long guildId = guild.getIdLong();
		long userId = user.getIdLong();
		return buildRankingEmbed("🎧 Personal Wrapped", user, "Top tracks requested by " + user.getAsMention() + ":",
				guild.getSelfMember().getColors().getPrimary(), stats.getUserTop(guildId, userId, DEFAULT_LIMIT),
				stats.getTotalUserPlays(guildId, userId), "You haven't requested any tracks on this server yet.");
	}
}