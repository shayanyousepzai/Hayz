// Generated from backend/app/tools/schemas.py (pydantic JSON schemas). Keep the two in step.
// Regenerate: see worker/README.md.
export const TOOL_DEFINITIONS = [
  {
    "name": "open_app",
    "description": "Open an app by name, or ask which one if unclear.",
    "parameters": {
      "additionalProperties": false,
      "description": "Open an app by name, or ask which one if unclear.",
      "properties": {
        "name": {
          "maxLength": 60,
          "minLength": 1,
          "title": "Name",
          "type": "string"
        }
      },
      "required": [
        "name"
      ],
      "title": "OpenApp",
      "type": "object"
    }
  },
  {
    "name": "set_alarm",
    "description": "Set an alarm at a time of day.",
    "parameters": {
      "additionalProperties": false,
      "description": "Set an alarm at a time of day.",
      "properties": {
        "hour": {
          "maximum": 23,
          "minimum": 0,
          "title": "Hour",
          "type": "integer"
        },
        "minute": {
          "maximum": 59,
          "minimum": 0,
          "title": "Minute",
          "type": "integer"
        },
        "label": {
          "anyOf": [
            {
              "maxLength": 80,
              "minLength": 1,
              "type": "string"
            },
            {
              "type": "null"
            }
          ],
          "default": null,
          "title": "Label"
        }
      },
      "required": [
        "hour",
        "minute"
      ],
      "title": "SetAlarm",
      "type": "object"
    }
  },
  {
    "name": "set_timer",
    "description": "Start a countdown timer.",
    "parameters": {
      "additionalProperties": false,
      "description": "Start a countdown timer.",
      "properties": {
        "seconds": {
          "maximum": 86400,
          "minimum": 1,
          "title": "Seconds",
          "type": "integer"
        },
        "label": {
          "anyOf": [
            {
              "maxLength": 80,
              "minLength": 1,
              "type": "string"
            },
            {
              "type": "null"
            }
          ],
          "default": null,
          "title": "Label"
        }
      },
      "required": [
        "seconds"
      ],
      "title": "SetTimer",
      "type": "object"
    }
  },
  {
    "name": "create_reminder",
    "description": "Remind the owner at a future moment.",
    "parameters": {
      "additionalProperties": false,
      "description": "Remind the owner at a future moment.",
      "properties": {
        "text": {
          "maxLength": 200,
          "minLength": 1,
          "title": "Text",
          "type": "string"
        },
        "at": {
          "description": "ISO 8601 with the UTC offset, for example 2026-11-28T18:00:00+05:30",
          "format": "date-time",
          "title": "At",
          "type": "string"
        }
      },
      "required": [
        "text",
        "at"
      ],
      "title": "CreateReminder",
      "type": "object"
    }
  },
  {
    "name": "create_note",
    "description": "Save a note.",
    "parameters": {
      "additionalProperties": false,
      "description": "Save a note.",
      "properties": {
        "text": {
          "maxLength": 2000,
          "minLength": 1,
          "title": "Text",
          "type": "string"
        }
      },
      "required": [
        "text"
      ],
      "title": "CreateNote",
      "type": "object"
    }
  },
  {
    "name": "open_navigation",
    "description": "Open the maps app with directions.",
    "parameters": {
      "additionalProperties": false,
      "description": "Open the maps app with directions.",
      "properties": {
        "destination": {
          "maxLength": 200,
          "minLength": 1,
          "title": "Destination",
          "type": "string"
        }
      },
      "required": [
        "destination"
      ],
      "title": "OpenNavigation",
      "type": "object"
    }
  },
  {
    "name": "create_calendar_event",
    "description": "Prepare a calendar event draft.",
    "parameters": {
      "additionalProperties": false,
      "description": "Prepare a calendar event draft.",
      "properties": {
        "title": {
          "maxLength": 200,
          "minLength": 1,
          "title": "Title",
          "type": "string"
        },
        "start": {
          "description": "ISO 8601 with the UTC offset, for example 2026-11-28T18:00:00+05:30",
          "format": "date-time",
          "title": "Start",
          "type": "string"
        },
        "end": {
          "description": "ISO 8601 with the UTC offset, for example 2026-11-28T18:00:00+05:30",
          "format": "date-time",
          "title": "End",
          "type": "string"
        },
        "location": {
          "anyOf": [
            {
              "maxLength": 200,
              "minLength": 1,
              "type": "string"
            },
            {
              "type": "null"
            }
          ],
          "default": null,
          "title": "Location"
        }
      },
      "required": [
        "title",
        "start",
        "end"
      ],
      "title": "CreateCalendarEvent",
      "type": "object"
    }
  },
  {
    "name": "call_contact",
    "description": "Call someone by name. The phone looks up the number and asks first.",
    "parameters": {
      "additionalProperties": false,
      "description": "Call someone by name. The phone looks up the number and asks first.",
      "properties": {
        "name": {
          "maxLength": 80,
          "minLength": 1,
          "title": "Name",
          "type": "string"
        }
      },
      "required": [
        "name"
      ],
      "title": "CallContact",
      "type": "object"
    }
  },
  {
    "name": "send_sms",
    "description": "Text someone by name. The phone reads it back and asks first.",
    "parameters": {
      "additionalProperties": false,
      "description": "Text someone by name. The phone reads it back and asks first.",
      "properties": {
        "name": {
          "maxLength": 80,
          "minLength": 1,
          "title": "Name",
          "type": "string"
        },
        "body": {
          "maxLength": 500,
          "minLength": 1,
          "title": "Body",
          "type": "string"
        }
      },
      "required": [
        "name",
        "body"
      ],
      "title": "SendSms",
      "type": "object"
    }
  },
  {
    "name": "whatsapp_message",
    "description": "Open a WhatsApp chat with the message ready. The owner taps Send.",
    "parameters": {
      "additionalProperties": false,
      "description": "Open a WhatsApp chat with the message ready. The owner taps Send.",
      "properties": {
        "name": {
          "maxLength": 80,
          "minLength": 1,
          "title": "Name",
          "type": "string"
        },
        "body": {
          "maxLength": 1000,
          "minLength": 1,
          "title": "Body",
          "type": "string"
        }
      },
      "required": [
        "name",
        "body"
      ],
      "title": "WhatsappMessage",
      "type": "object"
    }
  }
];
