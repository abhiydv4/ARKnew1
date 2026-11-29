package com.abhishekydv.arksurvival.engrams;

import java.util.List;

public record Engram(String id, int level, int cost, List<String> requires) {}
