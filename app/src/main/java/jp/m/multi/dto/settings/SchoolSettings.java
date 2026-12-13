package jp.m.multi.dto.settings;

import java.util.List;

public final class SchoolSettings {
    private SchoolSettings() { }

    public record School(String name, String opens, String closes, Long contact, String contactName,
                         boolean available, long version) { }
    public record Option(long id, String name) { }
    public record Homeroom(long id, String name, long version, String history) { }
    public record Table(List<String> headers, List<List<String>> rows) { }
    public record Catalog(List<Option> years,List<Option> departments,List<Option> courses,
                          List<Option> classes,List<Option> subjects,List<Option> programs,
                          List<Homeroom> homerooms) { }
    public record Page(School school, List<Option> contacts, Table table, Catalog catalog) { }
}
