package com.example.data

object StandingsCalculator {

    private data class MutableAccumulator(
        val teamId: String,
        val teamName: String,
        val teamTag: String,
        val accentColorHex: String,
        val logoBase64: String?,
        var played: Int = 0,
        var won: Int = 0,
        var drawn: Int = 0,
        var lost: Int = 0,
        var goalsFor: Int = 0,
        var goalsAgainst: Int = 0,
        val form: MutableList<Char> = mutableListOf()
    )

    fun computeStandings(
        teams: List<Team>,
        matches: List<Match>,
        seasonId: String,
        groupId: String?
    ): List<StandingRow> {
        val seasonTeams = teams.filter { team ->
            team.seasonId == seasonId &&
                team.statusEnum == TeamStatus.APPROVED &&
                (groupId == null || team.groupId == groupId)
        }

        val accumulators = LinkedHashMap<String, MutableAccumulator>()
        seasonTeams.forEach { team ->
            accumulators[team.id] = MutableAccumulator(
                teamId = team.id,
                teamName = team.name,
                teamTag = team.shortTag,
                accentColorHex = team.accentColorHex,
                logoBase64 = team.logoBase64
            )
        }

        val completedMatches = matches
            .filter { m ->
                m.seasonId == seasonId &&
                    (groupId == null || m.groupId == groupId) &&
                    m.statusEnum == MatchStatus.COMPLETED
            }
            .sortedWith(compareBy<Match> { it.matchweek }.thenBy { it.updatedAt ?: 0L })

        completedMatches.forEach { match ->
            val home = accumulators.getOrPut(match.homeTeamId) {
                MutableAccumulator(
                    teamId = match.homeTeamId,
                    teamName = match.homeTeamName,
                    teamTag = match.homeTeamTag,
                    accentColorHex = "#1D6BFF",
                    logoBase64 = null
                )
            }
            val away = accumulators.getOrPut(match.awayTeamId) {
                MutableAccumulator(
                    teamId = match.awayTeamId,
                    teamName = match.awayTeamName,
                    teamTag = match.awayTeamTag,
                    accentColorHex = "#8B5CF6",
                    logoBase64 = null
                )
            }

            val hg = match.homeScore.toInt()
            val ag = match.awayScore.toInt()

            home.played += 1
            away.played += 1
            home.goalsFor += hg
            home.goalsAgainst += ag
            away.goalsFor += ag
            away.goalsAgainst += hg

            when {
                hg > ag -> {
                    home.won += 1
                    away.lost += 1
                    home.form.add('W')
                    away.form.add('L')
                }
                hg < ag -> {
                    away.won += 1
                    home.lost += 1
                    away.form.add('W')
                    home.form.add('L')
                }
                else -> {
                    home.drawn += 1
                    away.drawn += 1
                    home.form.add('D')
                    away.form.add('D')
                }
            }
        }

        return accumulators.values
            .sortedWith(
                compareByDescending<MutableAccumulator> { it.won * 3 + it.drawn }
                    .thenByDescending { it.goalsFor - it.goalsAgainst }
                    .thenByDescending { it.goalsFor }
                    .thenBy { it.teamName.lowercase() }
            )
            .mapIndexed { index, acc ->
                StandingRow(
                    rank = index + 1,
                    teamId = acc.teamId,
                    teamName = acc.teamName,
                    teamTag = acc.teamTag,
                    accentColorHex = acc.accentColorHex,
                    logoBase64 = acc.logoBase64,
                    played = acc.played,
                    won = acc.won,
                    drawn = acc.drawn,
                    lost = acc.lost,
                    goalsFor = acc.goalsFor,
                    goalsAgainst = acc.goalsAgainst,
                    goalDifference = acc.goalsFor - acc.goalsAgainst,
                    points = acc.won * 3 + acc.drawn,
                    form = acc.form.takeLast(5)
                )
            }
    }

    fun computeHistoricalSummaries(
        seasons: List<Season>,
        approvedTeams: List<Team>,
        matches: List<Match>
    ): List<SeasonHistoricalSummary> {
        return seasons.map { season ->
            val seasonTeams = approvedTeams.filter { it.seasonId == season.id }
            val completed = matches.filter {
                it.seasonId == season.id && it.statusEnum == MatchStatus.COMPLETED
            }
            val totalGoals = completed.sumOf { (it.homeScore + it.awayScore).toInt() }
            val table = computeStandings(seasonTeams, completed, season.id, null)
            SeasonHistoricalSummary(
                season = season,
                approvedTeamsCount = seasonTeams.size,
                completedMatchesCount = completed.size,
                totalGoals = totalGoals,
                leaderName = table.firstOrNull()?.takeIf { it.played > 0 }?.teamName
            )
        }
    }
}
