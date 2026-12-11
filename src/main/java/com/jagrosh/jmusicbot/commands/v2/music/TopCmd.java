package com.jagrosh.jmusicbot.commands.v2.music;

import com.jagrosh.jdautilities.command.CommandEvent;
import com.jagrosh.jdautilities.command.SlashCommandEvent;
import com.jagrosh.jmusicbot.Bot;
import com.jagrosh.jmusicbot.stats.TrackStatsManager;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.MessageEmbed;

public class TopCmd extends AbstractTopCmd
{
	public TopCmd(Bot bot)
	{
		super(bot);
		this.name = "top";
		this.help = "mostra as músicas mais tocadas do servidor";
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
		return buildRankingEmbed("🏆 Top Músicas — " + guild.getName(), guild.getSelfMember().getColors().getPrimary(),
				stats.getServerTop(guildId, DEFAULT_LIMIT), stats.getTotalGuildPlays(guildId),
				"Nenhuma música foi registrada neste servidor ainda.");
	}
}