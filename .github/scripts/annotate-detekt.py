import os
import sys
import xml.etree.ElementTree as ET


def escape_data(value: str) -> str:
    return value.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")


def escape_property(value: str) -> str:
    return escape_data(value).replace(":", "%3A").replace(",", "%2C")


def main(report: str) -> None:
    if not os.path.exists(report):
        return
    for file_el in ET.parse(report).getroot().findall("file"):
        path = file_el.attrib.get("name", "")
        if os.path.isabs(path):
            path = os.path.relpath(path, os.getcwd())
        escaped_path = escape_property(path)
        for err in file_el.findall("error"):
            line = err.attrib.get("line", "1")
            col = err.attrib.get("column", "1")
            rule = escape_property(err.attrib.get("source", "detekt").removeprefix("detekt."))
            msg = escape_data(err.attrib.get("message", ""))
            print(f"::error file={escaped_path},line={line},col={col},title=Detekt ({rule})::{msg}")


if __name__ == "__main__":
    main(sys.argv[1])
